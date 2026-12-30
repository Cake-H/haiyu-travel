package cn.iocoder.yudao.module.haiyu.controller.admin.review;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalReviewApi.*;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalReviewApi;
import cn.iocoder.yudao.module.haiyu.controller.admin.review.vo.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 管理后台 - 海域租赁审核。 */
@Tag(name = "管理后台 - 海域租赁审核")
@RestController
@Validated
@RequestMapping("/haiyu/review")
@RequiredArgsConstructor
public class RentalReviewController {

    private final RentalReviewApi reviews;

    /** 查询门店待处理业务。 */
    @Operation(summary = "查询门店待处理业务")
    @GetMapping("/list")
    @PreAuthorize("@ss.hasPermission('haiyu:review:query')")
    public CommonResult<List<RentalReviewRespVO>> list(@RequestParam long storeId, @RequestParam Kind kind,
            @RequestParam(defaultValue = "0") long after) {
        return success(reviews.list(storeId, kind, after).stream()
                .map(row -> new RentalReviewRespVO(row.id(), row.number(), row.status(), row.detail())).toList());
    }

    /** 读取审核凭证照片。 */
    @Operation(summary = "读取审核凭证照片")
    @GetMapping("/photo")
    @PreAuthorize("@ss.hasPermission('haiyu:review:operate')")
    @cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog(responseEnable = false)
    public ResponseEntity<byte[]> photo(@RequestParam long storeId, @RequestParam long id, @RequestParam int slot)
            throws java.io.IOException {
        return ResponseEntity.ok().header("Cache-Control", "no-store").header("Content-Type", "image/jpeg")
                .body(reviews.photo(storeId, id, slot));
    }

    /** 查询门店业务配置。 */
    @Operation(summary = "查询门店业务配置")
    @GetMapping("/configuration")
    @PreAuthorize("@ss.hasPermission('haiyu:review:configure')")
    public CommonResult<RentalConfigurationRespVO> configuration(@RequestParam long storeId) {
        var config = reviews.configuration(storeId);
        var models = config.models().stream()
                .map(row -> new RentalTemplateRespVO(row.id(), row.name(), row.ref(), row.terms())).toList();
        return success(new RentalConfigurationRespVO(config.rates(), models, config.tiers()));
    }

    /** 处理指定类型的审核事项。 */
    @Operation(summary = "处理指定类型的审核事项")
    @PostMapping("/operate")
    @PreAuthorize("@ss.hasPermission('haiyu:review:operate')")
    public CommonResult<Boolean> operate(@RequestParam Kind kind, @Valid @RequestBody RentalReviewReqVO form) {
        reviews.operate(toReview(form), kind);
        return success(true);
    }

    /** 驳回订单变更。 */
    @Operation(summary = "驳回订单变更")
    @PostMapping("/decline")
    @PreAuthorize("@ss.hasPermission('haiyu:review:operate')")
    public CommonResult<Boolean> decline(@Valid @RequestBody RentalReviewReqVO form) {
        reviews.decline(toReview(form));
        return success(true);
    }

    /** 使已审批的订单变更生效。 */
    @Operation(summary = "使已审批的订单变更生效")
    @PostMapping("/apply")
    @PreAuthorize("@ss.hasPermission('haiyu:review:operate')")
    public CommonResult<Boolean> apply(@Valid @RequestBody RentalReviewReqVO form) {
        reviews.apply(toReview(form));
        return success(true);
    }

    /** 设置分时取消规则。 */
    @Operation(summary = "设置分时取消规则")
    @PostMapping("/cancellation")
    @PreAuthorize("@ss.hasPermission('haiyu:review:configure')")
    public CommonResult<Boolean> cancellation(@Valid @RequestBody RentalCancellationReqVO form) {
        var tiers = form.tiers().stream().map(tier -> new Tier(tier.hours(), tier.basisPoints())).toList();
        reviews.cancellation(new Cancellation(form.storeId(), tiers));
        return success(true);
    }

    /** 维护结算费率。 */
    @Operation(summary = "维护结算费率")
    @PostMapping("/rates")
    @PreAuthorize("@ss.hasPermission('haiyu:review:configure')")
    public CommonResult<Boolean> rates(@Valid @RequestBody RentalRateReqVO form) {
        reviews.rates(new Rate(form.storeId(), form.hourly(), form.cap(), form.energy(),
                form.includedKm(), form.excessKm()));
        return success(true);
    }

    /** 维护车型合同模板。 */
    @Operation(summary = "维护车型合同模板")
    @PostMapping("/template")
    @PreAuthorize("@ss.hasPermission('haiyu:review:configure')")
    public CommonResult<Boolean> template(@Valid @RequestBody RentalTemplateReqVO form) {
        reviews.template(new Template(form.storeId(), form.modelId(), form.reference(), form.text()));
        return success(true);
    }

    /** 稽核退回待补正的交接凭证。 */
    @Operation(summary = "退回交接凭证")
    @PostMapping("/handover/return")
    @PreAuthorize("@ss.hasPermission('haiyu:review:operate')")
    public CommonResult<Boolean> returnHandover(@Valid @RequestBody RentalReviewReqVO form) {
        reviews.returnHandover(toReview(form));
        return success(true);
    }

    /** 保持审核入口的金额单位为分。 */
    private static Review toReview(RentalReviewReqVO form) {
        return new Review(form.storeId(), form.id(), form.reason(), form.charge());
    }
}
