package com.example.hospital.consumption;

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

/** 消耗单入口。建单、过账、取消与作废各有独立接口，不让客户端直接修改状态。 */
@RestController
@RequestMapping("/api")
public class ConsumptionController {

    private final ConsumptionService consumptionService;

    /** 注入消耗服务，将建单、过账、取消与作废交给同一组业务规则处理。 */
    public ConsumptionController(ConsumptionService consumptionService) {
        this.consumptionService = consumptionService;
    }

    /** 收集批次与数量，单价、金额、科室库和账期均由服务器确定。 */
    public record CreateReq(List<ConsumptionService.LineQty> lines) {
    }

    /** 可按仓库、所属账期和状态组合查询。待确认单尚未归入账期，用账期筛选时要注意空值。 */
    @GetMapping("/consumptions")
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) Long warehouseId,
                                                  @RequestParam(required = false) Long periodId,
                                                  @RequestParam(required = false) String status) {
        return Result.ok(consumptionService.list(warehouseId, periodId, status));
    }

    /** 把明细交给服务保存待确认消耗。此时未生成负向流水。 */
    @PostMapping("/consumptions")
    public Result<Map<String, Object>> create(@RequestBody CreateReq req) {
        return Result.ok(consumptionService.create(req.lines()));
    }

    /** 按消耗单 id 取单头及所有行，明细里可区分入库批次约定价与历史单价快照。 */
    @GetMapping("/consumptions/{id}")
    public Result<Map<String, Object>> detail(@PathVariable long id) {
        return Result.ok(consumptionService.detail(id));
    }

    /** 确认实际使用，返回更新后的单头。可能因库存不足、过期或当月未开放而失败。 */
    @PostMapping("/consumptions/{id}/post")
    public Result<Map<String, Object>> post(@PathVariable long id) {
        return Result.ok(consumptionService.post(id));
    }

    /** 终止尚未入账的登记，不需要冲回，返回取消后的单头。 */
    @PostMapping("/consumptions/{id}/cancel")
    public Result<Map<String, Object>> cancel(@PathVariable long id) {
        return Result.ok(consumptionService.cancel(id));
    }

    /** 把原因和单号对应的主键交给整单作废事务。已关账时拒绝修改历史。 */
    @PostMapping("/consumptions/{id}/void")
    public Result<Map<String, Object>> voidOne(@PathVariable long id,
                                               @RequestParam(required = false) String reason) {
        return Result.ok(consumptionService.voidConsumption(id, reason));
    }
}
