package cn.iocoder.yudao.module.haiyu.controller.admin.finance;

import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.controller.admin.finance.vo.*;
import cn.iocoder.yudao.module.haiyu.enums.finance.ApprovalStageEnum;
import cn.iocoder.yudao.module.haiyu.service.finance.DepositChargeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 押金扣款")
@RestController
@Validated
@RequestMapping("/haiyu/finance/deposit")
@RequiredArgsConstructor
public class DepositChargeController {

    private final DepositChargeService service;

    /** 查询扣款及申诉任务。 */
    @Operation(summary = "查询扣款及申诉任务")
    @GetMapping("/list")
    @PreAuthorize("@ss.hasPermission('haiyu:review:query') and @ss.hasPermission('haiyu:finance:deposit-query')")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<List<DepositTaskRespVO>> list(@RequestParam @Positive long storeId,
            @RequestParam(defaultValue = "0") @PositiveOrZero long after) {
        return success(service.list(storeId, after).stream().map(t -> new DepositTaskRespVO(t.id(), t.orderId(),
                t.number(), t.amount(), t.kind(), t.source(), t.status(), t.dispute(), t.disputeStatus(),
                t.applicant())).toList());
    }

    /** 登记原单扣款。 */
    @Operation(summary = "登记原单扣款")
    @PostMapping("/request")
    @PreAuthorize("@ss.hasPermission('haiyu:finance:deposit-request')")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Long> request(@Valid @RequestBody DepositChargeReqVO form) {
        return success(service.request(new DepositChargeService.Request(form.storeId(), form.orderId(),
                form.kind(), form.sourceId(), form.fileId(), form.reason())));
    }

    /** 申请退还违章押金。 */
    @Operation(summary = "申请退还违章押金")
    @PostMapping("/release")
    @PreAuthorize("@ss.hasPermission('haiyu:finance:deposit-request')")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Long> release(@Valid @RequestBody DepositReleaseReqVO form) {
        return success(service.release(form.storeId(), form.orderId(), form.reason()));
    }

    /** 扣款初审。 */
    @Operation(summary = "扣款初审")
    @PostMapping("/first")
    @PreAuthorize("@ss.hasPermission('haiyu:review:first') and @ss.hasPermission('haiyu:finance:deposit-first')")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> first(@Valid @RequestBody DepositReviewReqVO form) {
        var review = new DepositChargeService.Review(form.storeId(), form.orderId(), form.actionId(), form.reason());
        service.approve(review, ApprovalStageEnum.FIRST);
        return success(true);
    }

    /** 扣款复核。 */
    @Operation(summary = "扣款复核")
    @PostMapping("/finance")
    @PreAuthorize("@ss.hasPermission('haiyu:review:finance') and @ss.hasPermission('haiyu:finance:deposit-finance')")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> finance(@Valid @RequestBody DepositReviewReqVO form) {
        var review = new DepositChargeService.Review(form.storeId(), form.orderId(), form.actionId(), form.reason());
        service.approve(review, ApprovalStageEnum.FINANCE);
        return success(true);
    }

    /** 撤销扣款或支持申诉。 */
    @Operation(summary = "撤销扣款或支持申诉")
    @PostMapping("/cancel")
    @PreAuthorize("@ss.hasPermission('haiyu:review:finance') and @ss.hasPermission('haiyu:finance:deposit-finance')")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> cancel(@Valid @RequestBody DepositReviewReqVO form) {
        var review = new DepositChargeService.Review(form.storeId(), form.orderId(), form.actionId(), form.reason());
        service.decide(review, true);
        return success(true);
    }

    /** 驳回申诉。 */
    @Operation(summary = "驳回申诉")
    @PostMapping("/uphold")
    @PreAuthorize("@ss.hasPermission('haiyu:review:finance') and @ss.hasPermission('haiyu:finance:deposit-finance')")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> uphold(@Valid @RequestBody DepositReviewReqVO form) {
        var review = new DepositChargeService.Review(form.storeId(), form.orderId(), form.actionId(), form.reason());
        service.decide(review, false);
        return success(true);
    }
}
