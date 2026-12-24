package com.example.hospital.requisition;

import com.example.hospital.common.Result;
import com.example.hospital.common.SessionUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 把需求申请和实物调拨暴露为两组资源。列表可直接走 Mapper，涉及流转的操作交给业务服务。 */
@RestController
@RequestMapping("/api")
public class RequisitionController {

    private final RequisitionService requisitionService;
    private final RequisitionMapper requisitionMapper;

    /** 注入请领服务和查询接口，读列表可以直接查询，单据状态变更统一进入服务层。 */
    public RequisitionController(RequisitionService requisitionService,
                                 RequisitionMapper requisitionMapper) {
        this.requisitionService = requisitionService;
        this.requisitionMapper = requisitionMapper;
    }

    /** 包含多个耗材与申请量。申请人和科室从当前会话确定。 */
    public record RequestCreateReq(List<RequisitionService.LineQty> lines) {
    }

    /** 审核提交行级核准量与整单意见。行号指请领明细主键，不能用耗材编号代替。 */
    public record ApproveReq(List<RequisitionService.ApproveLine> lines, String note) {
    }

    /** 以一个请领单为范围，携带各请领明细对应的批次和发放数量。 */
    public record IssueCreateReq(long requestId, List<RequisitionService.IssueLine> lines) {
    }

    /** 装入多个原发放行及拟退数量。后端用原发放事实还原科室、品种和批次。 */
    public record ReturnCreateReq(List<RequisitionService.ReturnLine> lines) {
    }

    /* ---------------- 请领单 ---------------- */

    /** 校验可读角色后，按所属科室和可选状态查请领列表。它不经过独立的列表服务方法。 */
    @GetMapping("/requests")
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) String status) {
        SessionUser.requireRole("DEPT", "CENTRAL", "FINANCE", "ADMIN");
        return Result.ok(requisitionMapper.listRequests(SessionUser.deptId(), status));
    }

    /** 将申请行交给服务，返回新建草稿。此步不扣中心库库存。 */
    @PostMapping("/requests")
    public Result<Map<String, Object>> create(@RequestBody RequestCreateReq req) {
        return Result.ok(requisitionService.createRequest(req.lines()));
    }

    /** 先检查请求者能否读该单，再回传带明细的单头。已发、待处理及退回量都在这条读路径计算。 */
    @GetMapping("/requests/{id}")
    public Result<Map<String, Object>> detail(@PathVariable long id) {
        var result = requisitionService.requestDetail(id);
        return Result.ok(result);
    }

    /** 提交已有草稿进入待审核，成功只返回操作结果。状态更新依赖服务端当前值。 */
    @PostMapping("/requests/{id}/submit")
    public Result<Void> submit(@PathVariable long id) {
        requisitionService.submit(id);
        return Result.ok();
    }

    /** 路径 id 指请领单，表单传每行核准量与意见。返回审核后的单头状态。 */
    @PostMapping("/requests/{id}/approve")
    public Result<Map<String, Object>> approve(@PathVariable long id, @RequestBody ApproveReq req) {
        return Result.ok(requisitionService.approve(id, req.lines(), req.note()));
    }

    /** 将关单原因传给服务，结束未继续发放的剩余需求。已发实物保留。 */
    @PostMapping("/requests/{id}/close")
    public Result<Map<String, Object>> close(@PathVariable long id,
                                             @RequestParam(required = false) String reason) {
        return Result.ok(requisitionService.close(id, reason));
    }

    /* ---------------- 调拨单（发放） ---------------- */

    /** 将请领编号和选批结果交给建发放单服务。响应中的调拨单仍待处理，占用可发额度。 */
    @PostMapping("/transfers")
    public Result<Map<String, Object>> createIssue(@RequestBody IssueCreateReq req) {
        return Result.ok(requisitionService.createIssue(req.requestId(), req.lines()));
    }

    /** 按仓库、调拨类型和状态筛选。科室只能看到自身作为调入或调出方的记录。 */
    @GetMapping("/transfers")
    public Result<List<Map<String, Object>>> transfers(@RequestParam(required = false) Long warehouseId,
                                                       @RequestParam(required = false) String type,
                                                       @RequestParam(required = false) String status) {
        SessionUser.requireRole("DEPT", "CENTRAL", "FINANCE", "ADMIN");
        return Result.ok(requisitionMapper.listTransfers(warehouseId, type, status, SessionUser.deptId()));
    }

    /** 给定调拨主键，服务检查两端仓库后返回带批次的调拨明细。 */
    @GetMapping("/transfers/{id}")
    public Result<Map<String, Object>> transferDetail(@PathVariable long id) {
        var result = requisitionService.transferDetail(id);
        return Result.ok(result);
    }

    /**
     * 先普通读单据类型，RETURN 走退回验收，其余进入发放服务。实际事务内重新锁读，
     * 单据不存在或类型不符仍会拒绝。两分支返回对象不同。
     */
    @PostMapping("/transfers/{id}/post")
    public Result<Map<String, Object>> postTransfer(@PathVariable long id) {
        Map<String, Object> head = requisitionMapper.findTransfer(id);
        if (head != null && "RETURN".equals(head.get("transferType"))) {
            return Result.ok(requisitionService.postReturn(id));
        }
        return Result.ok(requisitionService.postIssue(id));
    }

    /** 取消待处理单。角色、归属和状态由服务核实，不生成抵消流水。 */
    @PostMapping("/transfers/{id}/cancel")
    public Result<Map<String, Object>> cancelTransfer(@PathVariable long id) {
        return Result.ok(requisitionService.cancelTransfer(id));
    }

    /* ---------------- 退回 ---------------- */

    /** 仅科室角色可用，按当前科室查询历史发放行及剩余可退量。界面可能收到可退量为零的行。 */
    @GetMapping("/returnable-lines")
    public Result<List<Map<String, Object>>> returnable() {
        SessionUser.requireRole("DEPT");
        return Result.ok(requisitionMapper.listReturnableIssueLines(SessionUser.deptId()));
    }

    /** 提交原发放明细及数量，产生待验收退回单。实物变动发生在中心库确认时。 */
    @PostMapping("/returns")
    public Result<Map<String, Object>> createReturn(@RequestBody ReturnCreateReq req) {
        return Result.ok(requisitionService.createReturn(req.lines()));
    }
}
