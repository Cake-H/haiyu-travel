package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateEvidenceApi;
import cn.iocoder.yudao.module.haiyu.api.rental.FleetOperationApi;
import cn.iocoder.yudao.module.haiyu.api.rental.FleetTransferApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 海域小程序 · 车队管理。 */
@Tag(name = "海域小程序 · 车队管理")
@RestController
@RequestMapping("/haiyu/mini/fleet")
@RequiredArgsConstructor
@Validated
public class MiniFleetController {

    private final FleetOperationApi service;
    private final FleetTransferApi transfers;
    private final PrivateEvidenceApi evidence;

    /** 暂存车辆业务附件。 */
    @Operation(summary = "暂存车辆业务附件")
    @PostMapping("/attachment")
    @ApiAccessLog(requestEnable = false)
    @cn.iocoder.yudao.framework.ratelimiter.core.annotation.RateLimiter(time = 60, count = 20,
            keyResolver = cn.iocoder.yudao.framework.ratelimiter.core.keyresolver.impl.UserRateLimiterKeyResolver.class)
    public CommonResult<Long> attachment(@RequestParam org.springframework.web.multipart.MultipartFile file)
            throws java.io.IOException {
        return success(evidence.stage(file));
    }

    /** 查询待处理调拨。 */
    @Operation(summary = "查询待处理调拨")
    @GetMapping("/pending")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<List<FleetTransferApi.Transfer>> pending(@RequestParam @Positive long storeId) {
        return success(transfers.pending(storeId));
    }

    /** 登记车辆故障或维保记录。 */
    @Operation(summary = "登记车辆故障或维保记录")
    @PostMapping("/register")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> register(@Valid @RequestBody FleetOperationApi.RecordForm form) {
        service.register(form);
        return success(true);
    }

    /** 查询车辆故障。 */
    @Operation(summary = "查询车辆故障")
    @GetMapping("/faults")
    public CommonResult<List<FleetOperationApi.Fault>> faults(@RequestParam @Positive long storeId,
                                                            @RequestParam @Positive long vehicleId) {
        return success(service.faults(storeId, vehicleId));
    }

    /** 处理车辆维修。 */
    @Operation(summary = "处理车辆维修")
    @PostMapping("/maintain")
    public CommonResult<Boolean> maintain(@Valid @RequestBody FleetOperationApi.Maintenance form) {
        service.maintain(form);
        return success(true);
    }

    /** 恢复车辆使用。 */
    @Operation(summary = "恢复车辆使用")
    @PostMapping("/restore")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> restore(@Valid @RequestBody FleetOperationApi.Vehicle form) {
        service.restore(form);
        return success(true);
    }

    /** 登记车辆钥匙操作。 */
    @Operation(summary = "登记车辆钥匙操作")
    @PostMapping("/key")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> key(@Valid @RequestBody FleetOperationApi.Key form) {
        service.key(form);
        return success(true);
    }

    /** 申请跨门店调拨。 */
    @Operation(summary = "申请跨门店调拨")
    @PostMapping("/apply")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> apply(@Valid @RequestBody FleetTransferApi.Application form) {
        transfers.apply(form);
        return success(true);
    }

    /** 处理车辆调拨申请。 */
    @Operation(summary = "处理车辆调拨申请")
    @PostMapping("/process")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> process(@Valid @RequestBody FleetTransferApi.Decision form) {
        transfers.process(form);
        return success(true);
    }
}
