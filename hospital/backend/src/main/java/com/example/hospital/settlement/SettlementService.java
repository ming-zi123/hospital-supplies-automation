package com.example.hospital.settlement;

import com.example.hospital.common.BizException;
import com.example.hospital.common.DocNoService;
import com.example.hospital.common.SessionUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 账期与月度结算。
 *
 * 事务边界（报告 6.2 节「关闭账期及确认结算」）：
 * 关闭账期与消耗过账、作废共用同一账期行锁；
 * 确认结算先锁已关闭账期，再校验有效明细与重复结算，结算单、明细与总额在一个事务内写入。
 *
 * 并发去重有两道保障：
 * 1. 事务内先查 settlement 是否已存在（友好报错）；
 * 2. settlement 上的唯一约束 uk_settlement_period 兜底 —— 并发时第二笔会撞唯一键，整笔回滚。
 */
@Service
public class SettlementService {

    private final SettlementMapper settlementMapper;
    private final DocNoService docNoService;

    /** 使用结算映射接口锁定账期并归集费用，正式确认时再向单号服务申请结算单号。 */
    public SettlementService(SettlementMapper settlementMapper, DocNoService docNoService) {
        this.settlementMapper = settlementMapper;
        this.docNoService = docNoService;
    }

    /**
     * 限 FINANCE 和 ADMIN，返回按月份倒序的账期列表。
     * 列表中的单据数与结算明细行数不是同一口径。
     */
    public List<Map<String, Object>> listPeriods() {
        SessionUser.requireRole("FINANCE", "ADMIN");
        return settlementMapper.listPeriods();
    }

    /**
     * 将 yyyy-MM 转为该月第一天，写入后按日期回查。日期格式错误返回业务异常，
     * 同月重复创建由唯一键拦截。
     */
    @Transactional
    public Map<String, Object> createPeriod(String month) {
        SessionUser.requireRole("FINANCE");
        YearMonth ym;
        try {
            ym = YearMonth.parse(month);
        } catch (RuntimeException e) {
            throw new BizException("账期格式应为 yyyy-MM：" + month);
        }
        LocalDate monthFirst = ym.atDay(1);
        settlementMapper.insertPeriod(monthFirst);
        return settlementMapper.findPeriodByMonth(monthFirst);
    }

    /**
     * 锁定账期并检查开放状态。只有关闭当前月时才统计全部待确认消耗，存在则报 4274。
     * 保存关闭人与时间后内部调用 preview，共用外层事务。代码中没有禁止提前关闭未来月份的条件。
     */
    @Transactional
    public Map<String, Object> close(long periodId) {
        SessionUser.requireRole("FINANCE");
        Map<String, Object> p = settlementMapper.lockPeriod(periodId);
        if (p == null) {
            throw new BizException(4040, "账期不存在");
        }
        if (!"OPEN".equals(p.get("status"))) {
            throw new BizException(4270, "账期已关闭，无需重复关闭");
        }
        // 只有关闭“当前自然月”账期时才要求没有待确认消耗：PENDING 消耗的 period_id 为 NULL，
        // 过账时只会归属当前自然月账期；若此时关账，这些待确认单将无法再归属到该账期。
        // 非当前月账期不阻止（其待确认消耗过账时会归入当前月，不影响历史账期冻结）。
        LocalDate currentMonth = LocalDate.now().withDayOfMonth(1);
        if (currentMonth.equals(toMonthFirst(p.get("periodMonth")))) {
            int pendingConsumptions = settlementMapper.countPendingConsumptions();
            if (pendingConsumptions > 0) {
                throw new BizException(4274, String.format(
                        "当月仍有 %d 张待确认的消耗单，请先过账或取消后再关闭账期", pendingConsumptions));
            }
        }
        settlementMapper.closePeriod(periodId, SessionUser.uid(), LocalDateTime.now());
        return preview(periodId);
    }

    /**
     * 用只读事务分别查待结算明细、总额、科室分组，
     * 组织为 lines、totalAmount 和 deptSummary。独立调用不生成结算记录。
     */
    @Transactional(readOnly = true)
    public Map<String, Object> preview(long periodId) {
        SessionUser.requireRole("FINANCE", "ADMIN");
        List<Map<String, Object>> lines = settlementMapper.selectSettleableLines(periodId);
        BigDecimal total = settlementMapper.sumSettleable(periodId);
        LinkedHashMap<String, Object> result = new LinkedHashMap<>();
        result.put("periodId", periodId);
        result.put("lines", lines);
        result.put("deptSummary", settlementMapper.deptSummary(periodId, true));
        result.put("totalAmount", total);
        return result;
    }

    /**
     * 排他锁定账期，要求 CLOSED、尚无结算单且有有效待结算行。汇总后取 JS 号，
     * 插单头并逐条关联消耗明细。触发器检查跨月，唯一键阻止复用。后续任一明细失败都会撤销本次结算。
     */
    @Transactional
    public Map<String, Object> confirm(long periodId) {
        SessionUser.requireRole("FINANCE");
        long operator = SessionUser.uid();
        Map<String, Object> p = settlementMapper.lockPeriod(periodId);
        if (p == null) {
            throw new BizException(4040, "账期不存在");
        }
        if (!"CLOSED".equals(p.get("status"))) {
            throw new BizException(4271, "只有已关闭的账期可以确认结算，请先关闭账期");
        }
        Map<String, Object> existing = settlementMapper.findSettlementByPeriod(periodId);
        if (existing != null) {
            throw new BizException(4272, "该账期已确认结算单：" + existing.get("settlementNo"));
        }
        List<Map<String, Object>> lines = settlementMapper.selectSettleableLines(periodId);
        if (lines.isEmpty()) {
            throw new BizException(4273, "该账期没有可结算的有效消耗明细");
        }
        BigDecimal total = settlementMapper.sumSettleable(periodId);
        String settlementNo = docNoService.next("JS");
        settlementMapper.insertSettlement(periodId, settlementNo, operator, LocalDateTime.now(), total);
        long settlementId = settlementMapper.findSettlementIdByNo(settlementNo);
        for (Map<String, Object> line : lines) {
            settlementMapper.insertSettlementLine(settlementId,
                    ((Number) line.get("consumptionLineId")).longValue());
        }
        return settlementMapper.findSettlementByPeriod(periodId);
    }

    /**
     * 先按账期找结算头，再按结算主键读行，deptSummary 使用已纳入模式。
     * 未确认时抛 4040。
     */
    public Map<String, Object> detail(long periodId) {
        SessionUser.requireRole("FINANCE", "ADMIN");
        Map<String, Object> s = settlementMapper.findSettlementByPeriod(periodId);
        if (s == null) {
            throw new BizException(4040, "该账期尚未确认结算单");
        }
        LinkedHashMap<String, Object> result = new LinkedHashMap<>(s);
        result.put("lines", settlementMapper.listSettlementLines(((Number) s.get("id")).longValue()));
        result.put("deptSummary", settlementMapper.deptSummary(periodId, false));
        return result;
    }

    /**
     * 兼容 LocalDate、SQL Date、LocalDateTime 及日期字符串，
     * 统一提取日期。正常数据为月初由账期表检查约束保证。
     */
    private LocalDate toMonthFirst(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDate d) {
            return d;
        }
        if (value instanceof java.sql.Date d) {
            return d.toLocalDate();
        }
        if (value instanceof LocalDateTime dt) {
            return dt.toLocalDate();
        }
        String s = String.valueOf(value);
        return LocalDate.parse(s.length() >= 10 ? s.substring(0, 10) : s);
    }
}
