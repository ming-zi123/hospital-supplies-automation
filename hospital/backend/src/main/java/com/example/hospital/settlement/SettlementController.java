package com.example.hospital.settlement;

import com.example.hospital.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 财务模块按账期主键组织接口。相同的结算资源路径使用不同 HTTP 方法分别表示确认与读取。 */
@RestController
@RequestMapping("/api")
public class SettlementController {

    private final SettlementService settlementService;

    /** 注入结算服务，统一处理账期维护、关账、预览及结算凭证查询。 */
    public SettlementController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    /** 返回账期、关账信息、已确认结算信息与消耗单统计。 */
    @GetMapping("/periods")
    public Result<List<Map<String, Object>>> periods() {
        return Result.ok(settlementService.listPeriods());
    }

    /** 将年月参数交给财务服务解析。数据库以月初 DATE 表示整个月。 */
    @PostMapping("/periods")
    public Result<Map<String, Object>> createPeriod(@RequestParam String month) {
        return Result.ok(settlementService.createPeriod(month));
    }

    /** 请求冻结一个账期，成功后返回该期预览，尚未形成结算凭证。 */
    @PostMapping("/periods/{id}/close")
    public Result<Map<String, Object>> close(@PathVariable long id) {
        return Result.ok(settlementService.close(id));
    }

    /** 以账期为范围读取仍待结算的明细、分科汇总和总额。已确认后待结算值通常为零。 */
    @GetMapping("/periods/{id}/preview")
    public Result<Map<String, Object>> preview(@PathVariable long id) {
        return Result.ok(settlementService.preview(id));
    }

    /** 发起正式结算。成功得到结算头，若要展示批次明细还需调用读取接口。 */
    @PostMapping("/periods/{id}/settlement")
    public Result<Map<String, Object>> confirm(@PathVariable long id) {
        return Result.ok(settlementService.confirm(id));
    }

    /** 根据账期 id 取已确认结果。即使预览清零，历史费用仍能从该接口追溯。 */
    @GetMapping("/periods/{id}/settlement")
    public Result<Map<String, Object>> settlement(@PathVariable long id) {
        return Result.ok(settlementService.detail(id));
    }
}
