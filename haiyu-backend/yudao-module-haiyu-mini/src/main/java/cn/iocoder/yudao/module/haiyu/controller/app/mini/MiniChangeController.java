package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.DeliveryFeeApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalChangeApi;
import cn.iocoder.yudao.module.haiyu.controller.app.mini.vo.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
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

/** 海域小程序 · 订单变更。 */
@Tag(name = "海域小程序 · 订单变更")
@RestController
@RequestMapping("/haiyu/mini/change")
@RequiredArgsConstructor
@Validated
public class MiniChangeController {

    private final RentalChangeApi service;

    /** 预览订单变更费用。 */
    @Operation(summary = "预览订单变更费用")
    @PostMapping("/preview")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<MiniChangeRespVO> preview(@Valid @RequestBody MiniChangeReqVO form) {
        return success(toResponse(service.preview(toProposal(form))));
    }

    /** 提交订单变更申请。 */
    @Operation(summary = "提交订单变更申请")
    @PostMapping("/submit")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<MiniChangeRespVO> submit(@Valid @RequestBody MiniChangeReqVO form) {
        return success(toResponse(service.submit(toProposal(form))));
    }

    /** 查询订单变更历史。 */
    @Operation(summary = "查询订单变更历史")
    @GetMapping("/history")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<List<MiniChangeRespVO>> history(
            @RequestParam @NotBlank @Size(max = 40) String number,
            @RequestParam(required = false) @Positive Long storeId) {
        return success(service.history(number, storeId).stream().map(MiniChangeController::toResponse).toList());
    }

    /** 撤回本人尚未获批的申请。 */
    @Operation(summary = "撤回订单变更")
    @PostMapping("/withdraw")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> withdraw(@Valid @RequestBody MiniChangeWithdrawReqVO form) {
        service.withdraw(new RentalChangeApi.Withdrawal(form.number(), form.storeId(), form.changeNo()));
        return success(true);
    }

    /** 门店本地时间和金额原样交给租赁域校验。 */
    private static RentalChangeApi.Proposal toProposal(MiniChangeReqVO form) {
        var point = form.destination();
        var destination = point == null ? null
                : new DeliveryFeeApi.Destination(point.address(), point.latitude(), point.longitude());
        return new RentalChangeApi.Proposal(form.number(), form.storeId(), form.action(), form.start(), form.end(),
                destination, form.reason(), form.revision(), form.difference(), form.vehicleId());
    }

    /** 历史变更允许缺少协议状态和变更号。 */
    private static MiniChangeRespVO toResponse(RentalChangeApi.Result result) {
        return new MiniChangeRespVO(result.revision(), result.total(), result.difference(), result.penalty(),
                result.status(), result.action(), result.paid(), result.changeNo(), result.agreement());
    }
}
