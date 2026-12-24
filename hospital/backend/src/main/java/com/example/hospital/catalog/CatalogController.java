package com.example.hospital.catalog;

import com.example.hospital.common.BizException;
import com.example.hospital.common.Result;
import com.example.hospital.common.SessionUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 分类与耗材档案的增改查。写操作集中在管理员和中心库角色，
 * 修改历史引用过的规格还受 XML 条件限制。
 */
@RestController
@RequestMapping("/api")
public class CatalogController {

    private final CatalogMapper catalogMapper;

    /** 注入目录映射接口，分类和耗材的查询、保存由同一入口调用。 */
    public CatalogController(CatalogMapper catalogMapper) {
        this.catalogMapper = catalogMapper;
    }

    /** 已登录用户读取分类列表，用作目录筛选及编辑时的选项。 */
    @GetMapping("/item-categories")
    public Result<List<Map<String, Object>>> categories() {
        return Result.ok(catalogMapper.listCategories());
    }

    /** 校验四类角色，将可选关键字和状态交给 Mapper。查询结果同时带分类编号与名称。 */
    @GetMapping("/items")
    public Result<List<Map<String, Object>>> items(@RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) String status) {
        SessionUser.requireRole("DEPT", "CENTRAL", "FINANCE", "ADMIN");
        return Result.ok(catalogMapper.searchItems(keyword, status));
    }

    /** 分类编码和名称构成表单。服务器根据路径编号决定新增或修改。 */
    public record Category(String categoryCode, String categoryName) {}
    /** 提交分类主键、耗材编码、名称、单位、规格与厂家。价格随入库批次登记，同一品种能有多个采购价。 */
    public record Item(long categoryId, String itemCode, String itemName, String unit,
                       String spec, String manufacturer) {}

    /** 将编号设为空并复用 saveCategory，避免新增和编辑各写一套校验。 */
    @PostMapping("/item-categories")
    public Result<Void> createCategory(@RequestBody Category body) {
        return saveCategory(null, body);
    }

    /**
     * 检查角色、非空编码和名称。按是否有编号选择 INSERT 或 UPDATE，
     * 影响行数为零返回 4040。
     */
    @PutMapping("/item-categories/{id}")
    public Result<Void> saveCategory(@PathVariable Long id, @RequestBody Category body) {
        SessionUser.requireRole("ADMIN", "CENTRAL");
        if (blank(body.categoryCode()) || blank(body.categoryName())) {
            throw new BizException("分类编码及名称必填");
        }
        int rows = id == null ? catalogMapper.insertCategory(body) : catalogMapper.updateCategory(id, body);
        if (rows == 0) throw new BizException(4040, "分类不存在");
        return Result.ok();
    }

    /** 把新增表单传给 saveItem，空编号指示走插入分支。 */
    @PostMapping("/items")
    public Result<Void> createItem(@RequestBody Item body) {
        return saveItem(null, body);
    }

    /**
     * 要求分类编号为正，编码、名称和单位非空。已被批次或请领引用的品种受到保护，
     * 条件更新未命中时提示不存在或关键属性不可改。
     */
    @PutMapping("/items/{id}")
    public Result<Void> saveItem(@PathVariable Long id, @RequestBody Item body) {
        SessionUser.requireRole("ADMIN", "CENTRAL");
        if (body.categoryId() <= 0 || blank(body.itemCode()) || blank(body.itemName()) || blank(body.unit())) {
            throw new BizException("请填写分类、耗材编码、名称和单位");
        }
        int rows = id == null ? catalogMapper.insertItem(body) : catalogMapper.updateItem(id, body);
        if (rows == 0) throw new BizException(4040, "耗材不存在或已发生业务，不能修改编码、规格及单位");
        return Result.ok();
    }

    /** 同时处理 null 和纯空白字符串，使控制器的必填项判断保持一致。 */
    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    /** 只接受 ENABLED 和 DISABLED。停用保留历史引用，新入库和新请领会再检查启用状态。 */
    @PostMapping("/items/{id}/status")
    public Result<Void> changeStatus(@PathVariable long id, @RequestParam String status) {
        SessionUser.requireRole("ADMIN", "CENTRAL");
        if (!"ENABLED".equals(status) && !"DISABLED".equals(status)) {
            throw new BizException("状态只能是 ENABLED 或 DISABLED");
        }
        if (catalogMapper.updateItemStatus(id, status) == 0) throw new BizException(4040, "耗材不存在");
        return Result.ok();
    }
}
