package com.example.hospital.catalog;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/** 将目录表单映射到两张基础表。更新 item 还可能由数据库触发器产生审计记录。 */
@Mapper
public interface CatalogMapper {

    /** 读取分类的主键、编码、名称，按 id 排序，作为表单选项。 */
    List<Map<String, Object>> listCategories();

    /** 连接分类，按可选状态过滤，关键字对编码或名称做包含匹配。前置通配符使普通索引难以直接做前缀定位。 */
    List<Map<String, Object>> searchItems(@Param("keyword") String keyword,
                                          @Param("status") String status);

    /** 将表单编码和名称写入分类表。编码唯一性由数据库最终判定。 */
    int insertCategory(@Param("body") CatalogController.Category category);

    /** 按主键更新分类编码和名称。耗材仍引用原分类 id，因此更名无需逐行改耗材。 */
    int updateCategory(@Param("id") long id, @Param("body") CatalogController.Category category);

    /** 写分类外键及品种属性，启用状态使用表默认值。分类不存在或编码重复会触发约束。 */
    int insertItem(@Param("body") CatalogController.Item item);

    /**
     * 受保护字段为编码、单位和规格。用空值安全比较处理规格，关键字段改变时，
     * 必须同时不存在批次和请领引用。名称、厂家等仍可调整。
     */
    int updateItem(@Param("id") long id, @Param("body") CatalogController.Item item);

    /** 按编号更新状态，实际发生属性变化时触发目录审计。停用不删除库存。 */
    int updateItemStatus(@Param("id") long id, @Param("status") String status);

    /** 只取编号、编码、名称、单位和状态。建入库单与请领草稿前，用它确认品种存在且启用。 */
    Map<String, Object> findItem(@Param("id") long id);
}
