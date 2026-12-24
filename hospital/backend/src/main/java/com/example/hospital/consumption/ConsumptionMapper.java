package com.example.hospital.consumption;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 既处理消耗单据也读取账期共享锁。账期判定与财务关账对同一行加不同类型的锁。 */
@Mapper
public interface ConsumptionMapper {

    /** 插入单号、二级库和创建人，待确认状态下账期为空。 */
    int insertConsumption(@Param("consumptionNo") String consumptionNo,
                          @Param("warehouseId") long warehouseId,
                          @Param("createdBy") long createdBy);

    /** 根据唯一 XH 单号取得主键，填充明细的 consumption_id。 */
    Long findConsumptionIdByNo(@Param("consumptionNo") String consumptionNo);

    /** 初次只保存单头、内部批次和数量。价格与金额成对留空，过账时一次填齐。 */
    int insertLine(@Param("consumptionId") long consumptionId,
                   @Param("lotId") long lotId,
                   @Param("quantity") int quantity);

    /** 按单据 id 做 FOR UPDATE，返回当前状态、仓库与账期等校验字段。 */
    Map<String, Object> lockConsumption(@Param("id") long id);

    /**
     * 联接仓库、可选科室及账期，并计算该单明细金额。已作废记录仍可展示原金额，
     * 统计有效费用必须筛选状态。
     */
    Map<String, Object> findConsumption(@Param("id") long id);

    /** 将消耗行与批次、品种联接，按 lot_id 再按行号排序。稳定顺序用于多行扣减和冲回。 */
    List<Map<String, Object>> listLines(@Param("consumptionId") long consumptionId);

    /** 在同一次 UPDATE 内写入价格快照及行金额，使金额一致性检查能同时看到两个值。 */
    int setLinePosting(@Param("lineId") long lineId,
                       @Param("unitPrice") BigDecimal unitPrice,
                       @Param("amount") BigDecimal amount);

    /** 仅对待确认单写 POSTED、所属账期、过账人和时间。该状态要求上述归属信息完整。 */
    int updatePost(@Param("id") long id,
                   @Param("periodId") long periodId,
                   @Param("postedBy") long postedBy,
                   @Param("at") LocalDateTime at);

    /** 只更新原状态 POSTED 的单据，记录作废人、时间和原因。原过账信息不清空。 */
    int markVoided(@Param("id") long id,
                   @Param("voidedBy") long voidedBy,
                   @Param("at") LocalDateTime at,
                   @Param("reason") String reason);

    /** 限定 PENDING 更新为 CANCELLED，不填过账、作废或账期字段。调用者检查更新行数。 */
    int cancelConsumption(@Param("id") long id);

    /** 连接仓库与科室，用条件片段过滤状态、仓库、账期和所属科室。按单头倒序，金额按单内明细汇总。 */
    List<Map<String, Object>> listConsumptions(@Param("warehouseId") Long warehouseId,
                                               @Param("periodId") Long periodId,
                                               @Param("status") String status,
                                               @Param("deptId") Long deptId);

    /**
     * 限定月初日期与 OPEN，执行 FOR SHARE。未建月和已关账都不会命中，
     * 业务返回 4261。
     */
    Long findPeriodIdByMonth(@Param("monthFirst") LocalDate monthFirst);

    /** 按账期 id 加共享锁，同时返回状态。作废时需要区别账期不存在和已经关闭。 */
    Map<String, Object> lockPeriod(@Param("id") long id);
}
