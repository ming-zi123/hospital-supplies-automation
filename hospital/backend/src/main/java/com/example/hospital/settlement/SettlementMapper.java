package com.example.hospital.settlement;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 核心区别在是否已经被 settlement_line 引用。预览看未纳入行，
 * 确认后的追溯看已经保存的关联。
 */
@Mapper
public interface SettlementMapper {

    /** 左连关账人和结算头，同时统计已过账与已作废的消耗单数。空账期也能显示。 */
    List<Map<String, Object>> listPeriods();

    /** 按唯一月初日期查回 id 和状态，通常用于新建后的返回。 */
    Map<String, Object> findPeriodByMonth(@Param("monthFirst") LocalDate monthFirst);

    /** 保存月初日期，初始为开放。月份唯一且必须是该月第一天。 */
    int insertPeriod(@Param("monthFirst") LocalDate monthFirst);

    /**
     * 使用 FOR UPDATE 锁单个期间。与消耗服务的 FOR SHARE 冲突，
     * 确保结算冻结和日常入账有先后。
     */
    Map<String, Object> lockPeriod(@Param("id") long id);

    /** 只将 OPEN 改成 CLOSED，写关账人员与时间。此处不插结算头。 */
    int closePeriod(@Param("id") long id,
                    @Param("closedBy") long closedBy,
                    @Param("at") LocalDateTime at);

    /** 统计全库 PENDING 消耗单。它们没有 period_id，服务只在关闭当月时使用此结果。 */
    int countPendingConsumptions();

    /**
     * 连接单头、仓库、科室、批次及品种，左连结算明细再要求 sl.id IS NULL。
     * 只返回本期已过账且尚未纳入结算的行。
     */
    List<Map<String, Object>> selectSettleableLines(@Param("periodId") long periodId);

    /**
     * 采用与候选行一致的过滤条件累加 line_amount，空集合用零替代。
     * Java 接收 BigDecimal。
     */
    BigDecimal sumSettleable(@Param("periodId") long periodId);

    /** 写期间、JS 单号、确认人、时间和金额。period_id 唯一键限制每期至多一张结算单。 */
    int insertSettlement(@Param("periodId") long periodId,
                         @Param("settlementNo") String settlementNo,
                         @Param("confirmedBy") long confirmedBy,
                         @Param("at") LocalDateTime at,
                         @Param("totalAmount") BigDecimal totalAmount);

    /** 根据单号回查结算主键，后续逐行引用此主键。 */
    Long findSettlementIdByNo(@Param("settlementNo") String settlementNo);

    /** 只需传结算主键和消耗明细主键，金额保留在消耗行。触发器核状态和月份，唯一约束防止一行多结。 */
    int insertSettlementLine(@Param("settlementId") long settlementId,
                             @Param("consumptionLineId") long consumptionLineId);

    /** 按期间找确认凭证，附确认人和行数。确认前用于防重，确认后用于展示。 */
    Map<String, Object> findSettlementByPeriod(@Param("periodId") long periodId);

    /**
     * 以实际保存的结算行为起点，连接原消耗、仓库、科室、批次和耗材。按结算行编号追溯，
     * 不依赖当前待结算集合。
     */
    List<Map<String, Object>> listSettlementLines(@Param("settlementId") long settlementId);

    /**
     * 两种条件共用一份分组。待结算时检查不存在结算引用，已结算时要求存在属于本期的结算关联。
     * 按科室统计行数及金额并按金额降序。
     */
    List<Map<String, Object>> deptSummary(@Param("periodId") long periodId, @Param("pending") boolean pending);
}
