package com.example.hospital.requisition;

import com.example.hospital.catalog.CatalogMapper;
import com.example.hospital.common.BizException;
import com.example.hospital.common.DocNoService;
import com.example.hospital.common.SessionUser;
import com.example.hospital.inventory.InventoryMapper;
import com.example.hospital.inventory.StockService;
import com.example.hospital.system.SystemMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.HashMap;
import java.util.Comparator;
import org.springframework.transaction.annotation.Isolation;
import java.util.Map;

/**
 * 请领与调拨业务。
 *
 * 事务边界（报告 6.2 节「发放过账 / 退回过账」）：
 * 发放：锁定调拨单 → 锁定请领单 → 读取最新已发量 → 按 (仓库,批次) 升序锁库存 → 两库余额 + 两条流水 + 单据状态。
 * 退回：锁定调拨单 → 校验累计退回量 → 按固定顺序锁库存 → 两库余额 + 两条流水 + 单据状态。
 * 任一校验失败抛 BizException，事务整体回滚，两库余额与请领状态全部保持事务前结果。
 */
@Service
public class RequisitionService {

    private final RequisitionMapper requisitionMapper;
    private final InventoryMapper inventoryMapper;
    private final SystemMapper systemMapper;
    private final CatalogMapper catalogMapper;
    private final StockService stockService;
    private final DocNoService docNoService;

    /** 组合请领、库存、组织和目录查询，用单号服务建单，用库存服务完成两库间的出入账。 */
    public RequisitionService(RequisitionMapper requisitionMapper,
                              InventoryMapper inventoryMapper,
                              SystemMapper systemMapper,
                              CatalogMapper catalogMapper,
                              StockService stockService,
                              DocNoService docNoService) {
        this.requisitionMapper = requisitionMapper;
        this.inventoryMapper = inventoryMapper;
        this.systemMapper = systemMapper;
        this.catalogMapper = catalogMapper;
        this.stockService = stockService;
        this.docNoService = docNoService;
    }

    /* ===================== 请求体 ===================== */

    /** 创建草稿时的一种耗材和申请数量。请领时尚未选定具体批次。 */
    public record LineQty(long itemId, int requestedQty) {
    }

    /** 以请领明细 id 指认被审核项，并给出核准数量，核准量为零表示本行不发。 */
    public record ApproveLine(long lineId, int approvedQty) {
    }

    /** 把需求行、内部批次和实际拟发数量关联。一个需求行可拆成多个批次。 */
    public record IssueLine(long requestLineId, long lotId, int quantity) {
    }

    /** 只有原发放调拨行与拟退数量。原始记录决定本次引用的批次和请领行。 */
    public record ReturnLine(long originalIssueLineId, int quantity) {
    }

    /* ===================== 请领 ===================== */

    /**
     * 读取会话科室，检查行非空、申请量为正且耗材存在并启用。申请 SQ 单号，写草稿单头和明细，
     * 查回单头。同一张单同一耗材由组合唯一键防重。
     */
    @Transactional
    public Map<String, Object> createRequest(List<LineQty> lines) {
        SessionUser.requireRole("DEPT");
        long deptId = requireDept();
        if (lines == null || lines.isEmpty()) {
            throw new BizException("请领单至少要有一条明细");
        }
        for (LineQty l : lines) {
            if (l == null) {
                throw new BizException("请领明细不能为空");
            }
            if (l.requestedQty() <= 0) {
                throw new BizException("申请量必须大于零");
            }
            Map<String, Object> item = catalogMapper.findItem(l.itemId());
            if (item == null) {
                throw new BizException(4040, "耗材不存在：" + l.itemId());
            }
            if (!"ENABLED".equals(item.get("status"))) {
                throw new BizException(4210, "耗材已停用，不能发起新请领：" + item.get("itemCode"));
            }
        }
        String requestNo = docNoService.next("SQ");
        requisitionMapper.insertRequest(requestNo, deptId, SessionUser.uid());
        long requestId = requisitionMapper.findRequestIdByNo(requestNo);
        for (LineQty l : lines) {
            requisitionMapper.insertRequestLine(requestId, l.itemId(), l.requestedQty());
        }
        return requisitionMapper.findRequest(requestId);
    }

    /**
     * 锁定请领单，核对所属科室和 DRAFT。
     * 将状态改为 PENDING_APPROVAL 并记提交时间，重复提交抛 4220。
     */
    @Transactional
    public void submit(long requestId) {
        SessionUser.requireRole("DEPT");
        Map<String, Object> req = requisitionMapper.lockRequest(requestId);
        assertDepartment(req);
        if (!"DRAFT".equals(req.get("status"))) {
            throw new BizException(4220, "只有草稿状态的请领单可以提交");
        }
        requisitionMapper.submitRequest(requestId, LocalDateTime.now());
    }

    /**
     * 锁定待审核单并遍历数据库中真实存在的明细，遗漏的行核准量按零算。每行限定在零至申请量之间，
     * 超限报 4250。写审核人、意见和时间后重新汇总，全零驳回，否则转待发放。
     */
    @Transactional
    public Map<String, Object> approve(long requestId, List<ApproveLine> lines, String note) {
        SessionUser.requireRole("CENTRAL");
        Map<String, Object> req = requisitionMapper.lockRequest(requestId);
        if (req == null) {
            throw new BizException(4040, "请领单不存在");
        }
        if (!"PENDING_APPROVAL".equals(req.get("status"))) {
            throw new BizException(4221, "只有待审核状态的请领单可以审核");
        }
        List<Map<String, Object>> detail = requisitionMapper.listRequestLines(requestId);
        if (detail.isEmpty()) {
            throw new BizException("请领单没有明细，无法审核");
        }
        // 未在本次请求中出现的明细，核准量按 0 处理
        for (Map<String, Object> d : detail) {
            long lineId = ((Number) d.get("lineId")).longValue();
            int requested = ((Number) d.get("requestedQty")).intValue();
            int approved = 0;
            if (lines != null) {
                for (ApproveLine al : lines) {
                    if (al != null && al.lineId() == lineId) {
                        approved = al.approvedQty();
                    }
                }
            }
            if (approved < 0 || approved > requested) {
                throw new BizException(4250, String.format(
                        "核准量必须在 0 与申请量之间：明细 %d 申请 %d，核准 %d",
                        lineId, requested, approved));
            }
            requisitionMapper.approveLine(lineId, approved);
        }
        requisitionMapper.approveRequest(requestId, SessionUser.uid(), note, LocalDateTime.now());

        long approvedSum = 0;
        for (Map<String, Object> d : requisitionMapper.listRequestLines(requestId)) {
            Object v = d.get("approvedQty");
            if (v != null) {
                approvedSum += ((Number) v).intValue();
            }
        }
        if (approvedSum == 0) {
            requisitionMapper.updateRequestStatus(requestId, "REJECTED");
        } else {
            requisitionMapper.updateRequestStatus(requestId, "PENDING_ISSUE");
        }
        return requisitionMapper.findRequest(requestId);
    }

    /**
     * 只允许关闭待发放或部分发放单。先锁定请领单并统计未处理的发放单，若仍有占用则抛 4227。
     * 完成后不再允许创建发放单。
     */
    @Transactional
    public Map<String, Object> close(long requestId, String reason) {
        SessionUser.requireRole("CENTRAL");
        Map<String, Object> req = requisitionMapper.lockRequest(requestId);
        if (req == null) {
            throw new BizException(4040, "请领单不存在");
        }
        String st = String.valueOf(req.get("status"));
        if (!"PENDING_ISSUE".equals(st) && !"PARTIALLY_ISSUED".equals(st)) {
            throw new BizException(4222, "只有待发放或部分发放的请领单可以关单");
        }
        // 关单前必须没有待处理的发放单，否则这些发放单过账时会因请领已关闭而失败（形成悬挂单据）。
        // 退回单不占用请领发放额度，也不阻止关单。
        int pendingIssues = requisitionMapper.countPendingIssuesByRequest(requestId);
        if (pendingIssues > 0) {
            throw new BizException(4227, String.format(
                    "该请领单仍有 %d 张待处理的发放单，请先过账或取消后再关单", pendingIssues));
        }
        requisitionMapper.closeRequest(requestId, reason == null ? "手工关单" : reason);
        return requisitionMapper.findRequest(requestId);
    }

    /* ===================== 发放 ===================== */

    /**
     * 锁定请领单，合并相同请领行与批次的输入，再按请领行跨批次求和。
     * 保证已发量＋待处理量＋本次数量不超过核准量，并验证批次所属耗材。写 DB 单头与明细，不扣余额。
     * 检查的是发放额度，库存仍需过账时验证。
     */
    @Transactional
    public Map<String, Object> createIssue(long requestId, List<IssueLine> lines) {
        SessionUser.requireRole("CENTRAL");
        Map<String, Object> req = requisitionMapper.lockRequest(requestId);
        if (req == null) {
            throw new BizException(4040, "请领单不存在");
        }
        String st = String.valueOf(req.get("status"));
        if (!"PENDING_ISSUE".equals(st) && !"PARTIALLY_ISSUED".equals(st)) {
            throw new BizException(4223, "只有待发放或部分发放的请领单可以发放");
        }
        if (lines == null || lines.isEmpty()) {
            throw new BizException("发放单至少要有一条明细");
        }
        // 同一 (请领明细, 批次) 的重复行先合并，避免重复占用核准量或撞 transfer_line 唯一键
        List<IssueLine> merged = new ArrayList<>();
        Map<String, Integer> mergedIndex = new HashMap<>();
        for (IssueLine il : lines) {
            if (il == null || il.quantity() <= 0) {
                throw new BizException("发放数量必须大于零");
            }
            String key = il.requestLineId() + ":" + il.lotId();
            Integer idx = mergedIndex.get(key);
            if (idx == null) {
                mergedIndex.put(key, merged.size());
                merged.add(il);
            } else {
                IssueLine prev = merged.get(idx);
                long sum = (long) prev.quantity() + il.quantity();
                if (sum > Integer.MAX_VALUE) {
                    throw new BizException(4251, "发放数量合计超出允许范围");
                }
                merged.set(idx, new IssueLine(prev.requestLineId(), prev.lotId(), (int) sum));
            }
        }
        Map<Long, Long> requestedByLine = new HashMap<>();
        for (IssueLine il : merged) {
            requestedByLine.merge(il.requestLineId(), (long) il.quantity(), Long::sum);
        }
        long deptId = ((Number) req.get("departmentId")).longValue();
        long centralId = requireCentralWarehouse();
        Long subId = systemMapper.findSubWarehouseIdByDept(deptId);
        if (subId == null) {
            throw new BizException(4042, "该科室尚未配置二级库");
        }

        List<Map<String, Object>> detail = requisitionMapper.listRequestLines(requestId);
        for (IssueLine il : merged) {
            Map<String, Object> line = findLine(detail, il.requestLineId(), requestId);
            int approved = line.get("approvedQty") == null ? 0 : ((Number) line.get("approvedQty")).intValue();
            int issued = ((Number) line.get("issuedQty")).intValue();
            // 待处理（PENDING）发放单同样占用核准量：已过账 + 其他待处理单 + 本次合计不得超过核准量
            int pending = line.get("pendingQty") == null ? 0 : ((Number) line.get("pendingQty")).intValue();
            long inThisTransfer = requestedByLine.get(il.requestLineId());
            if ((long) issued + pending + inThisTransfer > approved) {
                throw new BizException(4251, String.format(
                        "发放量超过核准量：明细 %d 核准 %d，已发 %d，待处理 %d，本次 %d",
                        il.requestLineId(), approved, issued, pending, inThisTransfer));
            }
            Map<String, Object> lot = inventoryMapper.findLot(il.lotId());
            if (lot == null) {
                throw new BizException(4040, "批次不存在：" + il.lotId());
            }
            if (((Number) lot.get("itemId")).longValue() != ((Number) line.get("itemId")).longValue()) {
                throw new BizException(4252, "批次与请领明细的耗材不匹配");
            }
        }

        String transferNo = docNoService.next("DB");
        requisitionMapper.insertTransfer(transferNo, "ISSUE", centralId, subId, SessionUser.uid());
        long transferId = requisitionMapper.findTransferIdByNo(transferNo);
        for (IssueLine il : merged) {
            requisitionMapper.insertTransferLine(transferId, il.requestLineId(), il.lotId(), il.quantity(), null);
        }
        return requisitionMapper.findTransfer(transferId);
    }

    /**
     * 在读已提交隔离级别锁定调拨单与请领单，核类型、状态、两端仓库和品种。
     * 按行累计本单数量再与已发量相加，超核准报 4253。
     * 生成 ISSUE_OUT 和 ISSUE_IN 两端变动，统一排序过账，再推进请领状态。
     * 返回请领单头。
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> postIssue(long transferId) {
        SessionUser.requireRole("CENTRAL");
        long operator = SessionUser.uid();
        Map<String, Object> tr = requisitionMapper.lockTransfer(transferId);
        if (tr == null) {
            throw new BizException(4040, "调拨单不存在");
        }
        if (!"ISSUE".equals(tr.get("transferType"))) {
            throw new BizException(4224, "该单据不是发放单");
        }
        if (!"PENDING".equals(tr.get("status"))) {
            throw new BizException(4225, "CANCELLED".equals(tr.get("status"))
                    ? "单据已取消，不能过账" : "单据已过账，不能重复过账");
        }
        List<Map<String, Object>> tl = requisitionMapper.listTransferLines(transferId);
        if (tl.isEmpty()) {
            throw new BizException("发放单没有明细");
        }
        // 锁定请领单头，串行化同一请领的分次发放
        long requestId = requisitionMapper.findRequestIdByRequestLine(
                ((Number) tl.get(0).get("requestLineId")).longValue());
        Map<String, Object> request = requisitionMapper.lockRequest(requestId);
        if (request == null || !List.of("PENDING_ISSUE", "PARTIALLY_ISSUED").contains(request.get("status"))) {
            throw new BizException(4223, "请领已关单或已完成，无法继续发放");
        }
        Map<Long, Long> totals = new HashMap<>();

        List<Map<String, Object>> detail = requisitionMapper.listRequestLines(requestId);
        List<StockService.Move> moves = new ArrayList<>();
        long centralId = ((Number) tr.get("fromWarehouseId")).longValue();
        long subId = ((Number) tr.get("toWarehouseId")).longValue();
        Long departmentWarehouse = systemMapper.findSubWarehouseIdByDept(((Number) request.get("departmentId")).longValue());
        if (centralId != requireCentralWarehouse() || !Long.valueOf(subId).equals(departmentWarehouse)) {
            throw new BizException(4252, "发放仓库与请领科室不匹配");
        }
        for (Map<String, Object> line : tl) {
            long requestLineId = ((Number) line.get("requestLineId")).longValue();
            long lotId = ((Number) line.get("lotId")).longValue();
            int qty = ((Number) line.get("quantity")).intValue();
            long transferLineId = ((Number) line.get("lineId")).longValue();
            Map<String, Object> rl = findLine(detail, requestLineId, requestId);
            int approved = rl.get("approvedQty") == null ? 0 : ((Number) rl.get("approvedQty")).intValue();
            int issued = ((Number) rl.get("issuedQty")).intValue();
            if (!rl.get("itemId").equals(line.get("itemId")) || line.get("originalIssueLineId") != null) {
                throw new BizException(4252, "发放批次与请领明细不匹配");
            }
            long total = totals.merge(requestLineId, (long) qty, Long::sum);
            if (issued + total > approved) {
                throw new BizException(4253, String.format(
                        "并发发放超过核准量：明细 %d 核准 %d，已发 %d，本次 %d",
                        requestLineId, approved, issued, total));
            }
            moves.add(new StockService.Move(centralId, lotId, "ISSUE_OUT", -qty, null, transferLineId, null));
            moves.add(new StockService.Move(subId, lotId, "ISSUE_IN", qty, null, transferLineId, null));
        }
        // 按 (仓库, 批次) 升序加锁，两库同时变动
        stockService.applyOrdered(moves, operator);
        requisitionMapper.postTransfer(transferId, operator, LocalDateTime.now());

        advanceRequestStatus(requestId);
        return requisitionMapper.findRequest(requestId);
    }

    /* ===================== 退回 ===================== */

    /**
     * 按原发放行合并申请，从本科室可退集合取源记录。单行超额报 4255，
     * 同一批次跨来源合计超库存报 4259。建立反向 RETURN 单，
     * 当前逻辑尚未把其他待验收退单当作预留。
     */
    @Transactional
    public Map<String, Object> createReturn(List<ReturnLine> lines) {
        SessionUser.requireRole("DEPT");
        long deptId = requireDept();
        if (lines == null || lines.isEmpty()) {
            throw new BizException("退回单至少要有一条明细");
        }
        // 先按原发放行汇总（同一原发放行的重复行合并），数量逐行校验
        LinkedHashMap<Long, Long> qtyByOriginal = new LinkedHashMap<>();
        for (ReturnLine rl : lines) {
            if (rl == null || rl.quantity() <= 0) {
                throw new BizException("退回数量必须大于零");
            }
            qtyByOriginal.merge(rl.originalIssueLineId(), (long) rl.quantity(), Long::sum);
        }
        List<Map<String, Object>> returnable = requisitionMapper.listReturnableIssueLines(deptId);
        Map<Long, Map<String, Object>> sourceByOriginal = new HashMap<>();
        for (Map<String, Object> r : returnable) {
            sourceByOriginal.put(((Number) r.get("originalIssueLineId")).longValue(), r);
        }
        Long subId = systemMapper.findSubWarehouseIdByDept(deptId);
        long centralId = requireCentralWarehouse();
        if (subId == null) {
            throw new BizException(4042, "该科室尚未配置二级库");
        }

        Map<Long, Long> qtyByLot = new LinkedHashMap<>();
        for (Map.Entry<Long, Long> e : qtyByOriginal.entrySet()) {
            Map<String, Object> src = sourceByOriginal.get(e.getKey());
            if (src == null) {
                // 清单已排除过期批次与零可退记录，找不到即不可退
                throw new BizException(4254, "退回明细不属于本科室、已过期或当前不可退的发放记录："
                        + e.getKey());
            }
            int returnableQty = ((Number) src.get("returnableQty")).intValue();
            if (e.getValue() > returnableQty) {
                throw new BizException(4255, String.format(
                        "退回量超过可退量：原发放明细 %d 可退 %d，本次合计 %d",
                        e.getKey(), returnableQty, e.getValue()));
            }
            qtyByLot.merge(((Number) src.get("lotId")).longValue(), e.getValue(), Long::sum);
        }

        // 再按 (二级库, 批次) 汇总校验：不同原发放行可能来自同一批次，合计退回量不得超过该批次现存量
        for (Map.Entry<Long, Long> e : qtyByLot.entrySet()) {
            Integer onHand = requisitionMapper.findOnHandQty(subId, e.getKey());
            long available = onHand == null ? 0L : onHand.longValue();
            if (e.getValue() > available) {
                throw new BizException(4259, String.format(
                        "退回量超过二级库该批次现存量：批次 %d 现存 %d，本次退回合计 %d",
                        e.getKey(), available, e.getValue()));
            }
        }

        String transferNo = docNoService.next("DB");
        requisitionMapper.insertTransfer(transferNo, "RETURN", subId, centralId, SessionUser.uid());
        long transferId = requisitionMapper.findTransferIdByNo(transferNo);
        // 重复行已合并，一张退回单内每个原发放行只写一条明细（满足 uk_return_source）
        for (Map.Entry<Long, Long> e : qtyByOriginal.entrySet()) {
            Map<String, Object> src = sourceByOriginal.get(e.getKey());
            requisitionMapper.insertTransferLine(transferId,
                    ((Number) src.get("requestLineId")).longValue(),
                    ((Number) src.get("lotId")).longValue(),
                    Math.toIntExact(e.getValue()), e.getKey());
        }
        return requisitionMapper.findTransfer(transferId);
    }

    /**
     * 锁定退回单，按原发放行编号排序并逐行锁来源。验证批次、请领明细与两端仓库的反向关系，
     * 再检查累计已退量。通过后记 RETURN_OUT 和 RETURN_IN，最后返回已过账调拨单。
     * 退回不恢复请领额度。
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> postReturn(long transferId) {
        SessionUser.requireRole("CENTRAL");
        long operator = SessionUser.uid();
        Map<String, Object> tr = requisitionMapper.lockTransfer(transferId);
        if (tr == null) {
            throw new BizException(4040, "调拨单不存在");
        }
        if (!"RETURN".equals(tr.get("transferType"))) {
            throw new BizException(4226, "该单据不是退回单");
        }
        if (!"PENDING".equals(tr.get("status"))) {
            throw new BizException(4225, "CANCELLED".equals(tr.get("status"))
                    ? "单据已取消，不能过账" : "单据已过账，不能重复过账");
        }
        List<Map<String, Object>> tl = requisitionMapper.listTransferLines(transferId);
        long fromWh = ((Number) tr.get("fromWarehouseId")).longValue();
        long toWh = ((Number) tr.get("toWarehouseId")).longValue();

        List<StockService.Move> moves = new ArrayList<>();
        if (tl.isEmpty()) throw new BizException("退回单没有明细");
        // 先按原发放明细编号排序，使并发退回以相同次序锁定来源行，降低交叉等待的风险。
        tl.sort(Comparator.comparingLong(row -> ((Number) row.getOrDefault("originalIssueLineId", 0L)).longValue()));
        for (Map<String, Object> line : tl) {
            Object origObj = line.get("originalIssueLineId");
            if (origObj == null) {
                throw new BizException(4256, "退回明细必须引用原发放明细");
            }
            long origId = ((Number) origObj).longValue();
            Map<String, Object> orig = requisitionMapper.lockOriginalIssue(origId);
            if (orig == null) {
                throw new BizException(4040, "原发放明细不存在：" + origId);
            }
            if (!orig.get("lotId").equals(line.get("lotId"))
                    || !orig.get("requestLineId").equals(line.get("requestLineId"))
                    || ((Number) orig.get("fromWarehouseId")).longValue() != toWh
                    || ((Number) orig.get("toWarehouseId")).longValue() != fromWh) {
                throw new BizException(4257, "退回批次与原发放批次不一致");
            }
            int origQty = ((Number) orig.get("quantity")).intValue();
            int returned = requisitionMapper.sumReturnedByOriginalLine(origId);
            int qty = ((Number) line.get("quantity")).intValue();
            if ((long) returned + qty > origQty) {
                throw new BizException(4258, String.format(
                        "累计退回量超过原发放量：原发放 %d，已退 %d，本次 %d", origQty, returned, qty));
            }
            long lotId = ((Number) line.get("lotId")).longValue();
            long transferLineId = ((Number) line.get("lineId")).longValue();
            moves.add(new StockService.Move(fromWh, lotId, "RETURN_OUT", -qty, null, transferLineId, null));
            moves.add(new StockService.Move(toWh, lotId, "RETURN_IN", qty, null, transferLineId, null));
        }
        stockService.applyOrdered(moves, operator);
        requisitionMapper.postTransfer(transferId, operator, LocalDateTime.now());
        return requisitionMapper.findTransfer(transferId);
    }

    /* ===================== 取消待处理调拨单 ===================== */

    /**
     * 取消待处理的发放单或退回单：仅改状态为 CANCELLED，不写 posted_* 字段，不触碰库存。
     * 权限：CENTRAL 可取消任意 PENDING 调拨单；DEPT 只能取消本科室二级库发起的 PENDING 退回单。
     * 取消后的发放单不再占用核准量，取消后的退回单不再计入累计退回量。
     */
    @Transactional
    public Map<String, Object> cancelTransfer(long transferId) {
        SessionUser.requireRole("CENTRAL", "DEPT");
        Map<String, Object> tr = requisitionMapper.lockTransfer(transferId);
        if (tr == null) {
            throw new BizException(4040, "调拨单不存在");
        }
        if (SessionUser.hasRole("DEPT")) {
            long deptId = requireDept();
            Long subId = systemMapper.findSubWarehouseIdByDept(deptId);
            boolean isReturn = "RETURN".equals(tr.get("transferType"));
            boolean fromOwnSub = subId != null
                    && subId.longValue() == ((Number) tr.get("fromWarehouseId")).longValue();
            if (!isReturn || !fromOwnSub) {
                throw new BizException(4031, "只能取消本科室二级库发起的待处理退回单");
            }
        }
        String st = String.valueOf(tr.get("status"));
        if (!"PENDING".equals(st)) {
            String msg = "POSTED".equals(st) ? "单据已过账，不能取消"
                    : "CANCELLED".equals(st) ? "单据已取消，不能重复取消"
                    : "只有待处理的调拨单可以取消";
            throw new BizException(4228, msg);
        }
        int updated = requisitionMapper.cancelTransfer(transferId);
        if (updated != 1) {
            throw new BizException(4228, "调拨单状态已变化，请刷新后重试");
        }
        return requisitionMapper.findTransfer(transferId);
    }

    /* ===================== 内部工具 ===================== */

    /**
     * 读取各需求行已发量与核准量。已有发放且每行都达到核准量时完成，仍有欠发则为部分发放。
     * 退回量不从累计发放中扣除。
     */
    private void advanceRequestStatus(long requestId) {
        boolean allDone = true;
        boolean anyIssued = false;
        for (Map<String, Object> d : requisitionMapper.listRequestLines(requestId)) {
            int approved = d.get("approvedQty") == null ? 0 : ((Number) d.get("approvedQty")).intValue();
            int issued = ((Number) d.get("issuedQty")).intValue();
            if (issued > 0) {
                anyIssued = true;
            }
            if (approved > issued) {
                allDone = false;
            }
        }
        if (allDone && anyIssued) {
            requisitionMapper.updateRequestStatus(requestId, "COMPLETED");
        } else if (anyIssued) {
            requisitionMapper.updateRequestStatus(requestId, "PARTIALLY_ISSUED");
        }
    }

    /** 在当前请领单明细集合内按行号查找，防止把其他单的行号拼进本次发放。未找到返回 4040。 */
    private Map<String, Object> findLine(List<Map<String, Object>> detail, long lineId, long requestId) {
        for (Map<String, Object> d : detail) {
            if (((Number) d.get("lineId")).longValue() == lineId) {
                return d;
            }
        }
        throw new BizException(4040, "请领明细不属于该请领单：" + lineId);
    }

    /**
     * 普通查询单头，核对科室归属，再将 listRequestLines 结果挂在 lines 下。
     * 展示过程不占用写锁。
     */
    public Map<String, Object> requestDetail(long id) {
        Map<String, Object> head = requisitionMapper.findRequest(id);
        assertDepartment(head);
        head.put("lines", requisitionMapper.listRequestLines(id));
        return head;
    }

    /** 科室账号必须是调出或调入仓库所属方。通过后拼装明细，避免直接按调拨 id 读取其他科室的单据。 */
    public Map<String, Object> transferDetail(long id) {
        Map<String, Object> head = requisitionMapper.findTransfer(id);
        if (head == null) throw new BizException(4040, "调拨单不存在");
        if (SessionUser.hasRole("DEPT")) {
            Long sub = systemMapper.findSubWarehouseIdByDept(requireDept());
            if (sub == null || !(sub.equals(head.get("fromWarehouseId")) || sub.equals(head.get("toWarehouseId")))) {
                throw new BizException(4031, "只能查看本科室调拨单");
            }
        }
        head.put("lines", requisitionMapper.listTransferLines(id));
        return head;
    }

    /** 单据不存在报 4040，会话有科室绑定时必须与单据科室相同，否则报 4031。 */
    private void assertDepartment(Map<String, Object> req) {
        if (req == null) throw new BizException(4040, "请领单不存在");
        Long deptId = SessionUser.deptId();
        if (deptId != null && ((Number) req.get("departmentId")).longValue() != deptId) {
            throw new BizException(4031, "只能操作本科室的请领单");
        }
    }

    /** 从会话取不可缺少的科室编号，绑定缺失时中止操作，避免创建无科室的业务单。 */
    private long requireDept() {
        Long deptId = SessionUser.deptId();
        if (deptId == null) {
            throw new BizException(4032, "当前账号未绑定科室");
        }
        return deptId;
    }

    /** 查中心库主键。函数唯一索引只能限制至多一座，完全没建库仍需在这里报 4043。 */
    private long requireCentralWarehouse() {
        Long id = inventoryMapper.findCentralWarehouseId();
        if (id == null) {
            throw new BizException(4043, "未配置中心库");
        }
        return id;
    }
}
