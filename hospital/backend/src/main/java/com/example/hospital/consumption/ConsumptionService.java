package com.example.hospital.consumption;

import com.example.hospital.common.BizException;
import com.example.hospital.common.DocNoService;
import com.example.hospital.common.SessionUser;
import com.example.hospital.inventory.InventoryMapper;
import com.example.hospital.inventory.StockService;
import com.example.hospital.system.SystemMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 实际消耗与作废。
 *
 * 事务边界（报告 6.2 节「消耗与作废」）：
 * 先锁定账期（保证关闭账期与过账互斥），再锁消耗单，最后锁库存行；
 * 过账写余额扣减、流水、单价快照与明细金额；作废写原批次冲回流水。
 */
@Service
public class ConsumptionService {

    private final ConsumptionMapper consumptionMapper;
    private final InventoryMapper inventoryMapper;
    private final SystemMapper systemMapper;
    private final StockService stockService;
    private final DocNoService docNoService;

    /** 组合消耗、批次和组织查询，借助库存服务记账，借助单号服务分配消耗单号。 */
    public ConsumptionService(ConsumptionMapper consumptionMapper,
                              InventoryMapper inventoryMapper,
                              SystemMapper systemMapper,
                              StockService stockService,
                              DocNoService docNoService) {
        this.consumptionMapper = consumptionMapper;
        this.inventoryMapper = inventoryMapper;
        this.systemMapper = systemMapper;
        this.stockService = stockService;
        this.docNoService = docNoService;
    }

    /** 只接收 lotId 与数量。取价时服务连接批次记录，不能用前端传来的价格决定费用。 */
    public record LineQty(long lotId, int quantity) {
    }

    /**
     * 仅科室可建单，先找本科室二级库并校验行、正数及批次存在性。共享锁确认当月开放，
     * 取 XH 单号后写单头和行。此时没有绑定账期，没有预扣库存，同单重复批次会触碰唯一键。
     */
    @Transactional
    public Map<String, Object> create(List<LineQty> lines) {
        SessionUser.requireRole("DEPT");
        Long deptId = SessionUser.deptId();
        if (deptId == null) {
            throw new BizException(4032, "当前账号未绑定科室");
        }
        Long subId = systemMapper.findSubWarehouseIdByDept(deptId);
        if (subId == null) {
            throw new BizException(4042, "该科室尚未配置二级库");
        }
        if (lines == null || lines.isEmpty()) {
            throw new BizException("消耗单至少要有一条明细");
        }
        for (LineQty l : lines) {
            if (l == null) {
                throw new BizException("消耗明细不能为空");
            }
            if (l.quantity() <= 0) {
                throw new BizException("消耗量必须大于零");
            }
            if (inventoryMapper.findLot(l.lotId()) == null) {
                throw new BizException(4040, "批次不存在：" + l.lotId());
            }
        }
        // 登记时先对“当前自然月 OPEN 账期”加共享锁（FOR SHARE）：与关账的排他锁互斥，
        // 保证关账前统计待确认消耗时一定能看到本单，避免关账后留下永远无法过账的 PENDING 消耗。
        // 只有账期上的 S 锁，不锁任何已有消耗单，不会与过账/作废的 period S → consumption X 形成环。
        LocalDate monthFirst = LocalDate.now().withDayOfMonth(1);
        Long periodId = consumptionMapper.findPeriodIdByMonth(monthFirst);
        if (periodId == null) {
            throw new BizException(4261, "当月账期未开放，无法登记消耗：" + monthFirst);
        }
        String no = docNoService.next("XH");
        consumptionMapper.insertConsumption(no, subId, SessionUser.uid());
        long id = consumptionMapper.findConsumptionIdByNo(no);
        for (LineQty l : lines) {
            consumptionMapper.insertLine(id, l.lotId(), l.quantity());
        }
        return consumptionMapper.findConsumption(id);
    }

    /**
     * 先锁当月开放账期，再锁本人科室的待确认单。按批次顺序读取约定单价，
     * 每行写 CONSUMPTION 负流水、保存单价快照与舍入金额，最后归入当月并写过账人。
     * 后续一行不足时整张单回滚。
     */
    @Transactional
    public Map<String, Object> post(long consumptionId) {
        SessionUser.requireRole("DEPT");
        // 过账时按本地时间归属自然月账期；该月未开放则拒绝
        LocalDate monthFirst = LocalDate.now().withDayOfMonth(1);
        Long periodId = consumptionMapper.findPeriodIdByMonth(monthFirst);
        if (periodId == null) {
            throw new BizException(4261, "当月账期未开放，无法过账：" + monthFirst);
        }
        Map<String, Object> head = lockOwned(consumptionId);
        if (!"PENDING".equals(head.get("status"))) {
            throw new BizException(4260, "CANCELLED".equals(head.get("status"))
                    ? "消耗单已取消，不能过账" : "只有待确认的消耗单可以过账");
        }
        long warehouseId = ((Number) head.get("warehouseId")).longValue();
        List<Map<String, Object>> lines = consumptionMapper.listLines(consumptionId);
        if (lines.isEmpty()) {
            throw new BizException("消耗单没有明细");
        }
        long operator = SessionUser.uid();
        for (Map<String, Object> line : lines) {
            long lineId = ((Number) line.get("lineId")).longValue();
            long lotId = ((Number) line.get("lotId")).longValue();
            int qty = ((Number) line.get("quantity")).intValue();
            BigDecimal price = new BigDecimal(String.valueOf(line.get("agreedUnitPrice")));
            // 先扣库存（含余额校验与行锁），再固化单价与金额
            stockService.applySingle(warehouseId, lotId, "CONSUMPTION", -qty,
                    null, null, lineId, operator);
            consumptionMapper.setLinePosting(lineId, price, StockService.amount(qty, price));
        }
        consumptionMapper.updatePost(consumptionId, periodId, operator, LocalDateTime.now());
        return consumptionMapper.findConsumption(consumptionId);
    }

    /**
     * 科室或财务先普通读原单找所属账期，在读已提交下按账期、消耗单的顺序加锁并复核。
     * 开放时逐行写 CONSUMPTION_VOID 正流水，再标记整单作废。原因缺省用“整单作废”，
     * 原行保留供追溯。
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> voidConsumption(long consumptionId, String reason) {
        SessionUser.requireRole("DEPT", "FINANCE");
        Map<String, Object> head = consumptionMapper.findConsumption(consumptionId);
        if (head == null) {
            throw new BizException(4040, "消耗单不存在");
        }
        assertOwner(head);
        if (!"POSTED".equals(head.get("status"))) {
            throw new BizException(4262, "CANCELLED".equals(head.get("status"))
                    ? "消耗单已取消，不能作废" : "只有已过账的消耗单可以作废");
        }
        Object periodObj = head.get("periodId");
        if (periodObj == null) {
            throw new BizException(4263, "消耗单未归属账期");
        }
        long periodId = ((Number) periodObj).longValue();
        // 锁定账期：与"关闭账期"互斥，账期关闭后已归集数据冻结
        Map<String, Object> period = settlementLock(periodId);
        if (!"OPEN".equals(period.get("status"))) {
            throw new BizException(4264, "账期已关闭，消耗数据已冻结，不能作废");
        }
        head = lockOwned(consumptionId);
        if (!"POSTED".equals(head.get("status")) || !Long.valueOf(periodId).equals(asLong(head.get("periodId")))) {
            throw new BizException(4262, "消耗单状态或账期已变化");
        }
        long warehouseId = ((Number) head.get("warehouseId")).longValue();
        long operator = SessionUser.uid();
        for (Map<String, Object> line : consumptionMapper.listLines(consumptionId)) {
            long lineId = ((Number) line.get("lineId")).longValue();
            long lotId = ((Number) line.get("lotId")).longValue();
            int qty = ((Number) line.get("quantity")).intValue();
            stockService.applySingle(warehouseId, lotId, "CONSUMPTION_VOID", qty,
                    null, null, lineId, operator);
        }
        consumptionMapper.markVoided(consumptionId, operator, LocalDateTime.now(),
                reason == null ? "整单作废" : reason);
        return consumptionMapper.findConsumption(consumptionId);
    }

    /**
     * 取消待确认（PENDING）的消耗单：只改状态为 CANCELLED，不触碰库存、不写 period/posted/voided 字段。
     * 权限：DEPT 仅可取消本科室二级库的待确认单；FINANCE 可取消任意待确认单。
     * 取消后该单不再阻止关账，也不能再过账或作废；如需重新登记请新建消耗单。
     */
    @Transactional
    public Map<String, Object> cancel(long consumptionId) {
        SessionUser.requireRole("DEPT", "FINANCE");
        Map<String, Object> head = lockOwned(consumptionId);
        String st = String.valueOf(head.get("status"));
        if (!"PENDING".equals(st)) {
            String msg = "POSTED".equals(st) ? "消耗单已过账，不能取消"
                    : "VOIDED".equals(st) ? "消耗单已作废，不能取消"
                    : "CANCELLED".equals(st) ? "消耗单已取消，不能重复取消"
                    : "只有待确认的消耗单可以取消";
            throw new BizException(4265, msg);
        }
        int updated = consumptionMapper.cancelConsumption(consumptionId);
        if (updated != 1) {
            throw new BizException(4265, "消耗单状态已变化，请刷新后重试");
        }
        return consumptionMapper.findConsumption(consumptionId);
    }

    /** 按会话科室限制范围，叠加页面的仓库、期间和状态。四个角色都可查询，但科室不能扩大范围。 */
    public List<Map<String, Object>> list(Long warehouseId, Long periodId, String status) {
        Long deptId = SessionUser.deptId();
        SessionUser.requireRole("DEPT", "CENTRAL", "FINANCE", "ADMIN");
        return consumptionMapper.listConsumptions(warehouseId, periodId, status, deptId);
    }

    /** 查单头并验证所属仓库，挂上 lines 后返回。不存在报 4040，跨科室报 4031。 */
    public Map<String, Object> detail(long id) {
        Map<String, Object> head = consumptionMapper.findConsumption(id);
        if (head == null) {
            throw new BizException(4040, "消耗单不存在");
        }
        assertOwner(head);
        java.util.LinkedHashMap<String, Object> result = new java.util.LinkedHashMap<>(head);
        result.put("lines", consumptionMapper.listLines(id));
        return result;
    }

    /** 用排他锁取单再调用 assertOwner。将操作前核验和单头锁定放到同一事务内。 */
    private Map<String, Object> lockOwned(long id) {
        Map<String, Object> head = consumptionMapper.lockConsumption(id);
        if (head == null) throw new BizException(4040, "消耗单不存在");
        assertOwner(head);
        return head;
    }

    /**
     * 科室用户按 warehouse_id 反查 department_id 并比较。
     * 非科室角色是否允许执行写操作由各方法的 requireRole 决定。
     */
    private void assertOwner(Map<String, Object> head) {
        Long deptId = SessionUser.deptId();
        if (deptId != null) {
            Map<String, Object> wh = systemMapper.findWarehouse(((Number) head.get("warehouseId")).longValue());
            if (wh == null || !deptId.equals(asLong(wh.get("departmentId")))) {
                throw new BizException(4031, "只能查看本科室的消耗单");
            }
        }
    }

    /** 按原账期编号获取共享锁，缺失报 4040。作废时必须查原期间，不能用系统当前月份替代。 */
    private Map<String, Object> settlementLock(long periodId) {
        Map<String, Object> p = consumptionMapper.lockPeriod(periodId);
        if (p == null) {
            throw new BizException(4040, "账期不存在：" + periodId);
        }
        return p;
    }

    /**
     * 将 Map 内的可空 Number 安全转换为 Long，
     * 让不同 JDBC 数值类型能按统一类型比较。
     */
    private Long asLong(Object v) {
        return v == null ? null : ((Number) v).longValue();
    }
}
