package com.example.hospital.inventory;

import com.example.hospital.common.BizException;
import com.example.hospital.common.SessionUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 库存过账服务：系统内**唯一**允许修改 stock_balance 与写 stock_movement 的入口。
 *
 * 三条铁律（对应报告 6.2 节）：
 * 1. 必须在调用方开启的事务内执行（Propagation.MANDATORY），不允许自建事务，
 *    以保证"改余额 + 写流水 + 改单据状态"落在同一个事务里。
 * 2. 每次变动都先 ensureBalanceRow 再 lockBalance（SELECT ... FOR UPDATE），
 *    首次调入某仓库某批次时自动建零余额行。
 * 3. 一次业务涉及多行库存时，调用方必须按 (warehouse_id, lot_id) 升序依次加锁，
 *    避免两笔业务交叉加锁导致死锁 —— 见 applyOrdered。
 */
@Service
public class StockService {

    private final InventoryMapper inventoryMapper;

    /** 通过库存映射接口在调用方的事务内锁定余额、更新数量并追加流水。 */
    public StockService(InventoryMapper inventoryMapper) {
        this.inventoryMapper = inventoryMapper;
    }

    /**
     * 一次变动只描述一个仓库中的一个批次。deltaQty 正增负减，三个来源编号按流水种类互斥。
     * 一次两库调拨需要构造两个 Move。
     */
    public record Move(long warehouseId, long lotId, String movementType, int deltaQty,
                       Long receiptLotId, Long transferLineId, Long consumptionLineId) {
    }

    /**
     * 复制并按 warehouseId、lotId 排序，再逐项调用 apply。
     * 方向相反的两笔调拨仍按同一顺序申请库存行锁，降低死锁风险。调用方必须已经开启事务。
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void applyOrdered(List<Move> moves, long operatorId) {
        List<Move> sorted = new ArrayList<>(moves);
        sorted.sort(Comparator.comparingLong(Move::warehouseId).thenComparingLong(Move::lotId));
        for (Move mv : sorted) {
            apply(mv, operatorId);
        }
    }

    /**
     * 将分散的入参组装为 Move 后交给 apply。用于单库的入库、消耗和作废冲回，
     * 多个明细仍共享外层单据事务。
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void applySingle(long warehouseId, long lotId, String type, int delta,
                            Long receiptLotId, Long transferLineId, Long consumptionLineId,
                            long operatorId) {
        apply(new Move(warehouseId, lotId, type, delta, receiptLotId, transferLineId, consumptionLineId),
                operatorId);
    }

    /**
     * 拒绝零变动，查批次并核有效期。入库和冲回例外，到期日当天仍有效。先确保余额行存在再锁读，
     * 用 long 计算新余额。超出整数上限报 4241，负库存报 4240。通过后更新余额并插流水，
     * 任一步失败交由外层事务回滚。
     */
    private void apply(Move mv, long operatorId) {
        if (mv.deltaQty() == 0) {
            throw new BizException("流水变动量不能为零");
        }
        Map<String, Object> lot = inventoryMapper.findLot(mv.lotId());
        if (lot == null) {
            throw new BizException(4040, "批次不存在：" + mv.lotId());
        }
        // 到期日当天仍有效，次日起禁止发放、退回验收与正常消耗；入库与作废冲回不受此限
        if (!"RECEIPT".equals(mv.movementType()) && !"CONSUMPTION_VOID".equals(mv.movementType())) {
            LocalDate expiry = toLocalDate(lot.get("expiryDate"));
            if (expiry.isBefore(LocalDate.now())) {
                throw new BizException(4230, "批次已过期，禁止出库或消耗：" + lot.get("manufacturerLotNo"));
            }
        }

        LocalDateTime now = LocalDateTime.now();
        inventoryMapper.ensureBalanceRow(mv.warehouseId(), mv.lotId(), now);
        Integer current = inventoryMapper.lockBalance(mv.warehouseId(), mv.lotId());
        if (current == null) {
            throw new BizException(4041, "批次库存行缺失");
        }
        long after = (long) current + mv.deltaQty();
        if (after > Integer.MAX_VALUE) {
            throw new BizException(4241, "库存数量超出上限");
        }
        if (after < 0) {
            throw new BizException(4240, String.format(
                    "库存不足：仓库 %d 批次 %d 现存量 %d，本次需 %d",
                    mv.warehouseId(), mv.lotId(), current, -mv.deltaQty()));
        }
        inventoryMapper.increaseBalance(mv.warehouseId(), mv.lotId(), mv.deltaQty(), now);
        inventoryMapper.insertMovement(mv.warehouseId(), mv.lotId(), mv.movementType(),
                mv.deltaQty(), now, operatorId,
                mv.receiptLotId(), mv.transferLineId(), mv.consumptionLineId());
    }

    /**
     * 用 BigDecimal 计算数量乘批次约定价，按 HALF_UP 保留两位。每行先取分再累计，
     * 避免汇总后统一舍入产生不同结果。
     */
    public static BigDecimal amount(int qty, BigDecimal unitPrice) {
        return unitPrice.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 将驱动可能返回的 java.sql.Date、LocalDate 或日期字符串统一为 LocalDate，
     * 便于按自然日判断是否过期。
     */
    private static LocalDate toLocalDate(Object v) {
        if (v instanceof java.sql.Date d) {
            return d.toLocalDate();
        }
        if (v instanceof LocalDate d) {
            return d;
        }
        return LocalDate.parse(String.valueOf(v));
    }

    /**
     * 尝试读当前会话用户，遇到运行时异常回退到传入编号。当前业务路径显式传操作人，
     * 不应把辅助方法当成所有请求必经步骤。
     */
    static long currentOperator(long fallback) {
        try {
            return SessionUser.uid();
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
