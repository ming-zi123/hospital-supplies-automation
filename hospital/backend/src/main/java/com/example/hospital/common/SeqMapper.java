package com.example.hospital.common;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

/** 单号序列表的三个操作必须在同一事务中按顺序完成。锁定粒度是前缀与日期的组合。 */
@Mapper
public interface SeqMapper {

    /** 首次使用时插入 next_val=1，重复键走无实质变化的更新。已有序号不会被重置。 */
    int ensureSeq(@Param("key") String key, @Param("day") LocalDate day);

    /** 返回这一前缀当天的下一个序数并占有该行写锁。同日同前缀的其他取号事务等待，防止同时读取相同号码。 */
    Integer lockSeq(@Param("key") String key, @Param("day") LocalDate day);

    /** 对同一主键做 next_val + 1。旧值用于本次单号，递增后的值留给下一次取号。 */
    int bumpSeq(@Param("key") String key, @Param("day") LocalDate day);
}
