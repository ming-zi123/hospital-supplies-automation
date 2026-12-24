package com.example.hospital.system;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/** 用户及组织档案的读入口。仓库归属是库存、消耗、退回数据隔离的依据。 */
@Mapper
public interface SystemMapper {

    /**
     * 按唯一登录名查账号并左连科室，中心库和财务等无所属科室的用户也能被查到。
     * 返回的摘要仅用于服务端验证。
     */
    Map<String, Object> findUserByLogin(@Param("loginName") String loginName);

    /** 按主键列出科室编码、名称和状态。SQL 未限定启用状态，调用方能看到状态本身。 */
    List<Map<String, Object>> listDepartments();

    /**
     * 左连科室保留独立中心库，
     * 若传入 deptId 再限制 warehouse.department_id。
     * 返回仓库类别、名称和科室信息。
     */
    List<Map<String, Object>> listWarehouses(@Param("deptId") Long deptId);

    /** 按仓库主键读类型、科室与状态。消耗详情用它把单头的仓库编号反查到科室，进行对象级授权。 */
    Map<String, Object> findWarehouse(@Param("id") long id);

    /**
     * 用科室编号与 SUB 查二级库。如果没有配置会得到空值，建单服务据此报错。
     * 唯一键限制同科室不能有两座二级库。
     */
    Long findSubWarehouseIdByDept(@Param("deptId") long deptId);
}
