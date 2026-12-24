package com.example.hospital.inventory;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 库存模块数据访问：入库单、批次、余额、流水。
 * 所有余额与流水写入都必须经过 StockService，不在其他模块直接调用本 Mapper 的写方法。
 */
@Mapper
public interface InventoryMapper {

    /* ---------- 入库 ---------- */

    /** 按 CENTRAL 取第一座库的主键，未配置时服务拒绝建单。中心库的数量限制靠唯一索引。 */
    Long findCentralWarehouseId();

    /** 保存 RK 单号、仓库、供货凭证和创建人，得到待确认单头。暂不记录过账人和过账时间。 */
    int insertReceipt(@Param("receiptNo") String receiptNo,
                      @Param("warehouseId") long warehouseId,
                      @Param("supplierDocNo") String supplierDocNo,
                      @Param("createdBy") long createdBy);

    /** 将批次挂在入库单下，保存耗材、厂家批号、日期、件数和单价。后续单据使用内部批次主键。 */
    int insertLot(@Param("receiptId") long receiptId,
                  @Param("itemId") long itemId,
                  @Param("manufacturerLotNo") String manufacturerLotNo,
                  @Param("expiryDate") LocalDate expiryDate,
                  @Param("receivedQty") int receivedQty,
                  @Param("agreedUnitPrice") BigDecimal agreedUnitPrice);

    /** 按 id 读单头并左连过账人。未过账时人员允许为空，仍可展示整张单。 */
    Map<String, Object> findReceipt(@Param("id") long id);

    /**
     * 只读判断过账所需的核心列并加 FOR UPDATE。待前一事务完成后再判断状态，
     * 阻止同一单重复入库。
     */
    Map<String, Object> lockReceipt(@Param("id") long id);

    /** 凭唯一业务单号找回自增主键，用它填各批次的 receipt_id。避免靠全表最大编号猜测新主键。 */
    Long findReceiptIdByNo(@Param("receiptNo") String receiptNo);

    /** 联接品种名称和编码，按批次主键排列。返回数量与价格供详情展示及实际入库。 */
    List<Map<String, Object>> listReceiptLots(@Param("receiptId") long receiptId);

    /** 有条件地将待确认单改为已过账，同时写操作人和时间。余额和流水与该更新在同一事务内。 */
    int postReceipt(@Param("id") long id,
                    @Param("postedBy") long postedBy,
                    @Param("postedAt") LocalDateTime postedAt);

    /** 按单头倒序并用相关子查询统计批次数。多批到货仍只占一行。 */
    List<Map<String, Object>> listReceipts();

    /* ---------- 余额与流水（仅 StockService 调用） ---------- */

    /** 目标仓库首次接触某批次时插入零余额。主键已存在则执行等值更新，保留已有实物量。 */
    int ensureBalanceRow(@Param("warehouseId") long warehouseId,
                         @Param("lotId") long lotId,
                         @Param("now") LocalDateTime now);

    /** 以仓库和批次联合主键定位一行并执行 FOR UPDATE。得到的是加锁后的现存量，供扣减前复核。 */
    Integer lockBalance(@Param("warehouseId") long warehouseId,
                        @Param("lotId") long lotId);

    /**
     * 在数据库原值上加有符号增量，同时更新时间。方法名中的 increase 也能处理负数，
     * 是否允许由上层和非负约束把关。
     */
    int increaseBalance(@Param("warehouseId") long warehouseId,
                        @Param("lotId") long lotId,
                        @Param("delta") int delta,
                        @Param("now") LocalDateTime now);

    /**
     * 写入方向、数量、时间、操作人与唯一来源。可空 BIGINT 参数显式指定 JDBC 类型。
     * 来源类型、符号及唯一性由约束再次校验。
     */
    int insertMovement(@Param("warehouseId") long warehouseId,
                       @Param("lotId") long lotId,
                       @Param("movementType") String movementType,
                       @Param("deltaQty") int deltaQty,
                       @Param("postedAt") LocalDateTime postedAt,
                       @Param("operatorId") long operatorId,
                       @Param("receiptLotId") Long receiptLotId,
                       @Param("transferLineId") Long transferLineId,
                       @Param("consumptionLineId") Long consumptionLineId);

    /* ---------- 查询 ---------- */

    /**
     * 从 v_stock_available 取仓库、品种、批号、现存量和可用量。动态拼接筛选条件，
     * 按库型、仓库、有效期及批次排序。
     */
    List<Map<String, Object>> listBalances(@Param("warehouseId") Long warehouseId,
                                           @Param("itemId") Long itemId,
                                           @Param("onlyUsable") boolean onlyUsable,
                                           @Param("deptId") Long deptId);

    /**
     * 从流水向三类来源反查，COALESCE 选取适用的单据号。
     * 按时间和 id 排序可消除同一时刻的次序歧义。
     */
    List<Map<String, Object>> listMovements(@Param("warehouseId") Long warehouseId,
                                            @Param("lotId") Long lotId,
                                            @Param("deptId") Long deptId);

    /** 按内部批次号返回品种、批号、有效期及约定价等信息。发放核品种，库存服务检查效期，消耗据此计价。 */
    Map<String, Object> findLot(@Param("lotId") long lotId);
}
