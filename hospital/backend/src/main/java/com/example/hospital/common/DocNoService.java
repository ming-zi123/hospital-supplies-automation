package com.example.hospital.common;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 单号生成：前缀 + yyyyMMdd + 4 位序号，例 RK202612110001。
 *
 * 依赖 doc_sequence 的行锁（SELECT ... FOR UPDATE）串行发放，
 * 因此必须在调用方事务内执行（MANDATORY），单号与业务单据同生共死：
 * 事务回滚时序号也一并回滚，不会留下空号。
 */
@Service
public class DocNoService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final SeqMapper seqMapper;

    /** 注入序列映射接口，用于初始化、锁定和推进每日的单据序号。 */
    public DocNoService(SeqMapper seqMapper) {
        this.seqMapper = seqMapper;
    }

    /**
     * 取本机日期，初始化序列行，FOR UPDATE 读当前号，再递增。
     * 拼成前缀、yyyyMMdd 和至少四位序号。事务回滚会撤销序号更新。
     * 没有外层事务时 MANDATORY 拒绝执行。
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public String next(String prefix) {
        LocalDate today = LocalDate.now();
        seqMapper.ensureSeq(prefix, today);
        Integer next = seqMapper.lockSeq(prefix, today);
        if (next == null) {
            throw new BizException("单号序列缺失：" + prefix);
        }
        seqMapper.bumpSeq(prefix, today);
        return prefix + today.format(DAY) + String.format("%04d", next);
    }
}
