package com.example.hospital.inventory;

import com.example.hospital.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 入库单与库存查询的 HTTP 入口。接收表单和筛选条件，
 * 仓库权限和过账事务由 InventoryService 处理。
 */
@RestController
@RequestMapping("/api")
public class InventoryController {

    private final InventoryService inventoryService;

    /** 注入入库与库存服务，供单据处理、余额查询和流水追溯共用。 */
    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    /** 供应商单号放在单头，lots 是多条入库批次。页面不指定中心库编号，该值由服务查询。 */
    public record ReceiptCreateReq(String supplierDocNo, List<InventoryService.LotReq> lots) {
    }

    /** 返回当前入库单列表，适合先看状态再按主键取详情。 */
    @GetMapping("/receipts")
    public Result<List<Map<String, Object>>> receipts() {
        return Result.ok(inventoryService.listReceipts());
    }

    /** 拆出供货单号和批次集合交给建单服务。成功响应含批次，但此时还没有入库流水。 */
    @PostMapping("/receipts")
    public Result<Map<String, Object>> create(@RequestBody ReceiptCreateReq req) {
        return Result.ok(inventoryService.createReceipt(req.supplierDocNo(), req.lots()));
    }

    /** 按路径中的入库单 id 返回单头和 lots，避免列表查询直接展开每一批货。 */
    @GetMapping("/receipts/{id}")
    public Result<Map<String, Object>> detail(@PathVariable long id) {
        return Result.ok(inventoryService.detail(id));
    }

    /** 按单据主键确认整单。批次数量来自数据库，客户端不在确认时重新指定数量。 */
    @PostMapping("/receipts/{id}/post")
    public Result<Map<String, Object>> post(@PathVariable long id) {
        return Result.ok(inventoryService.postReceipt(id));
    }

    /** 转发仓库、耗材和只看可用批次的开关。科室限制由会话追加，不能用筛选条件替代权限。 */
    @GetMapping("/stock-balances")
    public Result<List<Map<String, Object>>> balances(@RequestParam(required = false) Long warehouseId,
                                                      @RequestParam(required = false) Long itemId,
                                                      @RequestParam(defaultValue = "false") boolean onlyUsable) {
        return Result.ok(inventoryService.listBalances(warehouseId, itemId, onlyUsable));
    }

    /** 用仓库与内部批次定位变动历史。应结合来源单号、变动方向及时间解释库存变化。 */
    @GetMapping("/stock-movements")
    public Result<List<Map<String, Object>>> movements(@RequestParam(required = false) Long warehouseId,
                                                       @RequestParam(required = false) Long lotId) {
        return Result.ok(inventoryService.listMovements(warehouseId, lotId));
    }
}
