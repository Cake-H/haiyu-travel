package cn.iocoder.yudao.module.haiyu.controller.admin.finance;

import cn.iocoder.yudao.module.haiyu.api.finance.RefundIntentApi;
import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.api.finance.RefundApprovalApi;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalRefundApi;
import cn.iocoder.yudao.module.haiyu.controller.admin.finance.vo.RefundReviewReqVO;
import cn.iocoder.yudao.module.haiyu.enums.finance.ApprovalStageEnum;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;
import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.framework.common.util.servlet.ServletUtils.getClientIP;

/** 后台退款复核与提交，沿用原有审核 URL 和权限。 */
@Tag(name = "管理后台 - 海域退款审核")
@Validated
@RestController
@RequestMapping("/haiyu/review")
@RequiredArgsConstructor
public class RentalRefundController {

    private final RefundApprovalApi approvals;
    private final RefundIntentApi intents;
    private final ObjectProvider<RentalRefundApi> refunds;

    /** 初审退款申请。 */
    @Operation(summary = "初审退款申请")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @PostMapping("/first")
    @PreAuthorize("@ss.hasPermission('haiyu:review:first')")
    public CommonResult<Boolean> first(@Valid @RequestBody RefundReviewReqVO form) {
        approvals.approve(form.storeId(), form.id(), ApprovalStageEnum.FIRST, form.reason());
        return success(true);
    }

    /** 财务复核退款申请。 */
    @Operation(summary = "财务复核退款申请")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @PostMapping("/finance")
    @PreAuthorize("@ss.hasPermission('haiyu:review:finance')")
    public CommonResult<Boolean> finance(@Valid @RequestBody RefundReviewReqVO form) {
        approvals.approve(form.storeId(), form.id(), ApprovalStageEnum.FINANCE, form.reason());
        return success(true);
    }

    /** 提交已审批退款，到账结果以渠道确认为准。 */
    @Operation(summary = "提交已审批退款，到账结果以渠道确认为准")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @PostMapping("/refund")
    @PreAuthorize("@ss.hasPermission('haiyu:review:finance')")
    public CommonResult<Boolean> refund(@Valid @RequestBody RefundReviewReqVO form) {
        RentalRefundApi service = refunds.getIfAvailable();
        if (service == null) {
            throw invalidParamException("支付交易尚未启用");
        }
        service.submitApproved(form.storeId(), form.id(), form.reason(), getClientIP());
        return success(true);
    }

    /** 在停发期间也允许财务核实未知结果，返回 true 仅代表找到原单。 */
    @Operation(summary = "查证处理中退款的 Pay 关联，不发起退款")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @PostMapping("/refund/inspect")
    @PreAuthorize("@ss.hasPermission('haiyu:review:finance')")
    public CommonResult<Boolean> inspect(@Valid @RequestBody RefundReviewReqVO form) {
        return success(intents.inspect(form.storeId(), form.id(), form.reason()));
    }

}
