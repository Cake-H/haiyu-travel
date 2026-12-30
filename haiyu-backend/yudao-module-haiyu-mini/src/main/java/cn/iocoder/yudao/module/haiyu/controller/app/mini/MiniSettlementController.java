package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalSettlementApi;
import cn.iocoder.yudao.module.haiyu.controller.app.mini.vo.SettlementAmountRespVO;
import cn.iocoder.yudao.module.haiyu.controller.app.mini.vo.SettlementCalculationReqVO;
import cn.iocoder.yudao.module.haiyu.controller.app.mini.vo.SettlementConfirmationReqVO;
import cn.iocoder.yudao.module.haiyu.controller.app.mini.vo.SettlementDisputeReqVO;
import cn.iocoder.yudao.module.haiyu.controller.app.mini.vo.SettlementSummaryRespVO;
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

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 海域小程序 · 还车结算。 */
@Tag(name = "海域小程序 · 还车结算")
@RestController
@RequestMapping("/haiyu/mini/settlement")
@RequiredArgsConstructor
@Validated
public class MiniSettlementController {

    private final RentalSettlementApi service;

    /** 查看交接证据和结算明细。 */
    @Operation(summary = "查看交接证据和结算明细")
    @GetMapping("/summary")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<SettlementSummaryRespVO> summary(
            @RequestParam @NotBlank @Size(max = 40) String number,
            @RequestParam(required = false) @Positive Long storeId) {
        return success(SettlementSummaryRespVO.from(service.summary(number, storeId)));
    }

    /** 计算订单结算金额。 */
    @Operation(summary = "计算订单结算金额")
    @PostMapping("/calculate")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<SettlementAmountRespVO> calculate(@Valid @RequestBody SettlementCalculationReqVO form) {
        var request = new RentalSettlementApi.Calculation(form.number(), form.storeId());
        return success(SettlementAmountRespVO.from(service.calculate(request)));
    }

    /** 确认指定版本的结算单。 */
    @Operation(summary = "确认指定版本的结算单")
    @PostMapping("/confirm")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> confirm(@Valid @RequestBody SettlementConfirmationReqVO form) {
        service.confirm(new RentalSettlementApi.Confirmation(form.number(), form.revision()));
        return success(true);
    }

    /** 对扣费事项提出异议。 */
    @Operation(summary = "对扣费事项提出异议")
    @PostMapping("/dispute")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> dispute(@Valid @RequestBody SettlementDisputeReqVO form) {
        service.dispute(new RentalSettlementApi.Dispute(form.number(), form.actionId(), form.reason()));
        return success(true);
    }
}
