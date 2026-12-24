package com.example.hospital.requisition;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 请领与调拨数据访问。库存余额变动不在此处发生，统一交给 StockService。
 */
@Mapper
public interface RequisitionMapper {

    /* ---------- 请领单 ---------- */

    /** 写请领编号、科室和申请人，草稿尚无核准结果。 */
    int insertRequest(@Param("requestNo") String requestNo,
                      @Param("deptId") long deptId,
                      @Param("applicantId") long applicantId);

    /** 用请领单主键关联耗材和申请量。核准量在审核之前为空，和审核后核准量为零含义不同。 */
    int insertRequestLine(@Param("requestId") long requestId,
                          @Param("itemId") long itemId,
                          @Param("requestedQty") int requestedQty);

    /** 按主键 FOR UPDATE 读取状态与科室。提交、审核、关单和发放借此串行检查同一张单。 */
    Map<String, Object> lockRequest(@Param("id") long id);

    /** 连接科室、申请人和可选审核人。使用不同用户别名区分创建和审核行为。 */
    Map<String, Object> findRequest(@Param("id") long id);

    /**
     * 三个子查询先按请领行分别聚合已过账发放、待处理发放、已过账退回，再左连明细并以零补空。
     * 这样不会因多条发放和多条退回互相组合而重复求和。这里 pendingQty 是待处理占用。
     */
    List<Map<String, Object>> listRequestLines(@Param("requestId") long requestId);

    /** 按科室和单据状态动态过滤，相关子查询统计单内行数，按主键倒序。 */
    List<Map<String, Object>> listRequests(@Param("deptId") Long deptId,
                                           @Param("status") String status);

    /** 限定原状态 DRAFT 再写提交时间和待审核状态，作为服务锁后判断之外的条件保护。 */
    int submitRequest(@Param("id") long id, @Param("submittedAt") LocalDateTime submittedAt);

    /** 按明细主键更新核准量。调用者只遍历当前单的有效明细，表约束限制上下界。 */
    int approveLine(@Param("lineId") long lineId, @Param("approvedQty") int approvedQty);

    /** 写审核人、审核时间和意见。最终驳回或待发放状态由服务汇总后另行更新。 */
    int approveRequest(@Param("id") long id,
                       @Param("approverId") long approverId,
                       @Param("note") String note,
                       @Param("at") LocalDateTime at);

    /** 只改给定请领单的状态。调用者判断允许的流转方向，CHECK 仅保证状态值在集合内。 */
    int updateRequestStatus(@Param("id") long id, @Param("status") String status);

    /** 写 CLOSED 与关单原因，保留已发历史。关单前是否有待处理发放由上层检查。 */
    int closeRequest(@Param("id") long id, @Param("reason") String reason);

    /**
     * 经调拨明细回连请领行，用 COUNT DISTINCT 按调拨单去重。
     * 多批次的同一张发放单只计一次。
     */
    int countPendingIssuesByRequest(@Param("requestId") long requestId);

    /* ---------- 调拨单 ---------- */

    /**
     * 写 DB 单号、调拨类型、来源库、目标库和经办人。ISSUE 与 RETURN 共用表，
     * 方向相反。
     */
    int insertTransfer(@Param("transferNo") String transferNo,
                       @Param("type") String type,
                       @Param("fromWarehouseId") long fromWarehouseId,
                       @Param("toWarehouseId") long toWarehouseId,
                       @Param("operatorId") long operatorId);

    /** 落实单头、请领行、批次和数量。发放时原发放行为空，退回时该字段自引用历史调拨行。 */
    int insertTransferLine(@Param("transferId") long transferId,
                           @Param("requestLineId") long requestLineId,
                           @Param("lotId") long lotId,
                           @Param("quantity") int quantity,
                           @Param("originalIssueLineId") Long originalIssueLineId);

    /** 单头 FOR UPDATE，过账和取消竞争同一条记录，先完成的一方改变状态。 */
    Map<String, Object> lockTransfer(@Param("id") long id);

    /**
     * 连接两座仓库与关联需求，LIMIT 1 供单头和分流使用。完整行集合还要另查，
     * 不能从首行推断所有来源。
     */
    Map<String, Object> findTransfer(@Param("id") long id);

    /** 将调拨行连到批次和耗材，按行主键返回。服务据此核对品种、原发放行和本次数量。 */
    List<Map<String, Object>> listTransferLines(@Param("transferId") long transferId);

    /** 只将 PENDING 改为 POSTED，同时保存过账人和时间。与两端流水同事务。 */
    int postTransfer(@Param("id") long id,
                     @Param("postedBy") long postedBy,
                     @Param("at") LocalDateTime at);

    /** 只将待处理改成 CANCELLED。在并发变化下可能命中零行，服务据此拒绝。 */
    int cancelTransfer(@Param("id") long id);

    /** 两次连接仓库，科室条件取调入或调出任一端匹配，另外可叠加仓库号、业务类型和状态。 */
    List<Map<String, Object>> listTransfers(@Param("warehouseId") Long warehouseId,
                                            @Param("type") String type,
                                            @Param("status") String status,
                                            @Param("deptId") Long deptId);

    /** 按原发放行累计已经过账的 RETURN 数量，排除待处理及取消单，用于验收上限复核。 */
    Integer sumReturnedByOriginalLine(@Param("originalIssueLineId") long originalIssueLineId);

    /**
     * 从本科室有效发放出发，扣除已退量，再用 LEAST 与该批次现存量比较。过滤过期批次，
     * 但不会统一剔除零可退行。
     */
    List<Map<String, Object>> listReturnableIssueLines(@Param("deptId") Long deptId);

    /** 查指定仓库和批次的余额。用于退回建单时跨原发放行合并核算，最终扣减仍要重新加锁。 */
    Integer findOnHandQty(@Param("warehouseId") long warehouseId,
                          @Param("lotId") long lotId);

    /**
     * 定位已经发放的来源记录，FOR UPDATE OF tl 锁住来源明细，
     * 验收时在锁内重算累计已退量。
     */
    Map<String, Object> lockOriginalIssue(@Param("id") long id);

    /** 从需求行反查请领单，过账时由已保存明细定位应锁的请领单。 */
    Long findRequestIdByRequestLine(@Param("requestLineId") long requestLineId);

    /** 用唯一 SQ 单号回查单头主键，批量插入需求行时复用。 */
    Long findRequestIdByNo(@Param("requestNo") String requestNo);

    /** 用唯一 DB 单号回查调拨主键。发放与退回建单都经此取得子表外键。 */
    Long findTransferIdByNo(@Param("transferNo") String transferNo);
}
