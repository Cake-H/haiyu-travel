package cn.iocoder.yudao.module.haiyu.controller.admin.store;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StoreDeliveryRuleVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StoreServiceHourVO;
import cn.iocoder.yudao.module.haiyu.service.store.StoreRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 管理后台 - 门店营业时段与上门配送规则配置。 */
@Tag(name = "管理后台 - 海域门店营业与配送规则")
@RestController
@RequestMapping("/haiyu/store")
@Validated
@RequiredArgsConstructor
public class StoreRuleController {

    private final StoreRuleService storeRuleService;

    /** 查询门店营业与服务时段。 */
    @Operation(summary = "查询门店营业与服务时段")
    @GetMapping("/{storeId}/hours")
    @PreAuthorize("@ss.hasPermission('haiyu:store:query')")
    public CommonResult<List<StoreServiceHourVO>> listHours(@PathVariable @Positive Long storeId) {
        return success(storeRuleService.listServiceHours(storeId));
    }

    /** 替换保存门店营业与服务时段。 */
    @Operation(summary = "保存门店营业与服务时段")
    @PutMapping("/{storeId}/hours")
    @PreAuthorize("@ss.hasPermission('haiyu:store:update')")
    public CommonResult<Boolean> replaceHours(@PathVariable @Positive Long storeId,
                                              @Valid @RequestBody List<@Valid StoreServiceHourVO> items) {
        storeRuleService.replaceServiceHours(storeId, items);
        return success(true);
    }

    /** 查询门店上门配送规则。 */
    @Operation(summary = "查询门店上门配送规则")
    @GetMapping("/{storeId}/delivery-rules")
    @PreAuthorize("@ss.hasPermission('haiyu:store:query')")
    public CommonResult<List<StoreDeliveryRuleVO>> listDeliveryRules(@PathVariable @Positive Long storeId) {
        return success(storeRuleService.listDeliveryRules(storeId));
    }

    /** 新增或修改门店上门配送规则。 */
    @Operation(summary = "保存门店上门配送规则")
    @PostMapping("/{storeId}/delivery-rules")
    @PreAuthorize("@ss.hasPermission('haiyu:store:update')")
    public CommonResult<Boolean> saveDeliveryRule(@PathVariable @Positive Long storeId,
                                                  @Valid @RequestBody StoreDeliveryRuleVO rule) {
        storeRuleService.saveDeliveryRule(storeId, rule);
        return success(true);
    }

    /** 删除门店上门配送规则。 */
    @Operation(summary = "删除门店上门配送规则")
    @DeleteMapping("/{storeId}/delivery-rules/{ruleId}")
    @PreAuthorize("@ss.hasPermission('haiyu:store:update')")
    public CommonResult<Boolean> deleteDeliveryRule(@PathVariable @Positive Long storeId,
                                                    @PathVariable @Positive Long ruleId) {
        storeRuleService.deleteDeliveryRule(storeId, ruleId);
        return success(true);
    }
}
