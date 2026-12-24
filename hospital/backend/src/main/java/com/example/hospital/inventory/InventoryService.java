package com.example.hospital.inventory;

import com.example.hospital.catalog.CatalogMapper;
import com.example.hospital.common.BizException;
import com.example.hospital.common.DocNoService;
import com.example.hospital.common.SessionUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 入库业务与库存查询。
 *
 * 事务边界（报告 6.2 节「确认入库」）：
 * 锁定入库单 → 校验状态与批次 → 逐批次写中心库余额与入库流水 → 同一事务内置为已过账。
 * 任一批次失败则整单回滚，余额与流水均无新增。
 */
@Service
public class InventoryService {

    private final InventoryMapper inventoryMapper;
    private final CatalogMapper catalogMapper;
    private final StockService stockService;
    private final DocNoService docNoService;

    /** 注入入库与目录映射接口，以及库存和单号服务，供建单校验与整单过账使用。 */
    public InventoryService(InventoryMapper inventoryMapper,
                            CatalogMapper catalogMapper,
                            StockService stockService,
                            DocNoService docNoService) {
        this.inventoryMapper = inventoryMapper;
        this.catalogMapper = catalogMapper;
        this.stockService = stockService;
        this.docNoService = docNoService;
    }

    /** 单个批次的品种、厂家批号、有效期、数量和约定价。相同品种不同到货记录分别持有自己的成本依据。 */
    public record LotReq(long itemId, String manufacturerLotNo, LocalDate expiryDate,
                         int quantity, BigDecimal unitPrice) {
    }

    /**
     * 校验批次集合、中心库、数量、单价、批号、日期及耗材启用状态。取 RK 单号，
     * 插入单头并按单号查回 id，再逐批写 stock_lot。任一批次失败回滚整单。
     * 此处只检查有效期是否已填写。
     */
    @Transactional
    public Map<String, Object> createReceipt(String supplierDocNo, List<LotReq> lots) {
        SessionUser.requireRole("CENTRAL", "ADMIN");
        if (lots == null || lots.isEmpty()) {
            throw new BizException("入库单至少要有一条批次明细");
        }
        Long centralId = inventoryMapper.findCentralWarehouseId();
        if (centralId == null) {
            throw new BizException(4043, "未配置中心库");
        }
        for (LotReq l : lots) {
            if (l.quantity() <= 0) {
                throw new BizException("入库量必须大于零");
            }
            if (l.unitPrice() == null || l.unitPrice().signum() < 0) {
                throw new BizException("约定单价不能为空或负数");
            }
            if (l.manufacturerLotNo() == null || l.manufacturerLotNo().isBlank()) {
                throw new BizException("厂家批号不能为空");
            }
            if (l.expiryDate() == null) {
                throw new BizException("有效期不能为空");
            }
            Map<String, Object> item = catalogMapper.findItem(l.itemId());
            if (item == null) {
                throw new BizException(4040, "耗材不存在：" + l.itemId());
            }
            if (!"ENABLED".equals(item.get("status"))) {
                throw new BizException(4211, "耗材已停用，不能新入库：" + item.get("itemCode"));
            }
        }
        String receiptNo = docNoService.next("RK");
        inventoryMapper.insertReceipt(receiptNo, centralId, supplierDocNo, SessionUser.uid());
        long receiptId = inventoryMapper.findReceiptIdByNo(receiptNo);
        for (LotReq l : lots) {
            inventoryMapper.insertLot(receiptId, l.itemId(), l.manufacturerLotNo(),
                    l.expiryDate(), l.quantity(), l.unitPrice());
        }
        return detail(receiptId);
    }

    /**
     * 锁定入库单，要求 PENDING 且存在批次。读取保存的数量，
     * 对每批调用 applySingle 写正向 RECEIPT，最后登记过账人和时间。
     * 重复提交在锁后读到已过账状态，返回 4225。此处没有再次检查品种启用状态。
     */
    @Transactional
    public Map<String, Object> postReceipt(long receiptId) {
        SessionUser.requireRole("CENTRAL", "ADMIN");
        long operator = SessionUser.uid();
        Map<String, Object> head = inventoryMapper.lockReceipt(receiptId);
        if (head == null) {
            throw new BizException(4040, "入库单不存在");
        }
        if (!"PENDING".equals(head.get("status"))) {
            throw new BizException(4225, "单据已过账，不能重复过账");
        }
        long warehouseId = ((Number) head.get("warehouseId")).longValue();
        List<Map<String, Object>> lots = inventoryMapper.listReceiptLots(receiptId);
        if (lots.isEmpty()) {
            throw new BizException("入库单没有批次明细");
        }
        for (Map<String, Object> lot : lots) {
            long lotId = ((Number) lot.get("id")).longValue();
            int qty = ((Number) lot.get("receivedQty")).intValue();
            // 入库流水的来源列填 receipt_lot_id，唯一约束 uk_mv_receipt 保证一单一批次只能写一次
            stockService.applySingle(warehouseId, lotId, "RECEIPT", qty, lotId, null, null, operator);
        }
        inventoryMapper.postReceipt(receiptId, operator, LocalDateTime.now());
        return detail(receiptId);
    }

    /** 限中心库和管理员，返回按新到旧排列的单头和批次数，未按科室拆分。 */
    public List<Map<String, Object>> listReceipts() {
        SessionUser.requireRole("CENTRAL", "ADMIN");
        return inventoryMapper.listReceipts();
    }

    /** 找不到单头报 4040，存在时复制字段并挂上 lots。建单和过账结束时也复用它回读结果。 */
    public Map<String, Object> detail(long receiptId) {
        SessionUser.requireRole("CENTRAL", "ADMIN");
        Map<String, Object> head = inventoryMapper.findReceipt(receiptId);
        if (head == null) {
            throw new BizException(4040, "入库单不存在");
        }
        java.util.LinkedHashMap<String, Object> result = new java.util.LinkedHashMap<>(head);
        result.put("lots", inventoryMapper.listReceiptLots(receiptId));
        return result;
    }

    /** 四角色共用，读取会话科室作为独立条件，转给按视图查询的 Mapper。实物量与可用量都能返回。 */
    public List<Map<String, Object>> listBalances(Long warehouseId, Long itemId, boolean onlyUsable) {
        SessionUser.requireRole("DEPT", "CENTRAL", "FINANCE", "ADMIN");
        Long deptId = SessionUser.deptId();
        return inventoryMapper.listBalances(warehouseId, itemId, onlyUsable, deptId);
    }

    /** 组合用户选择的仓库、批次及服务端科室条件。查询历史流水不改变当前库存。 */
    public List<Map<String, Object>> listMovements(Long warehouseId, Long lotId) {
        SessionUser.requireRole("DEPT", "CENTRAL", "FINANCE", "ADMIN");
        return inventoryMapper.listMovements(warehouseId, lotId, SessionUser.deptId());
    }
}
