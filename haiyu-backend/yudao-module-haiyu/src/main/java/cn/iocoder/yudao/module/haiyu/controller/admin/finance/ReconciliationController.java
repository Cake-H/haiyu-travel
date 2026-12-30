package cn.iocoder.yudao.module.haiyu.controller.admin.finance;

import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.controller.admin.finance.vo.*;
import cn.iocoder.yudao.module.haiyu.service.finance.ReconciliationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 资金对账")
@RestController
@Validated
@RequestMapping("/haiyu/finance/reconciliation")
@RequiredArgsConstructor
public class ReconciliationController {

    private final ReconciliationService service;

    /** 导入并核对私有账单。 */
    @Operation(summary = "导入并核对私有账单")
    @PostMapping("/import")
    @PreAuthorize("@ss.hasPermission('haiyu:report:payment') and @ss.hasPermission('pay:order:query') and @ss.hasPermission('pay:refund:query') and @ss.hasPermission('haiyu:finance:import')")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<ReconciliationRespVO> reconcile(@Valid @ModelAttribute ReconciliationImportReqVO form,
            @RequestParam("file") MultipartFile file) throws IOException {
        var result = service.reconcile(form.accountId(), form.day(), form.type(), file.getBytes());
        return success(new ReconciliationRespVO(result.batchId(), result.imported(), result.differences()));
    }

    /** 查询差异工单。 */
    @Operation(summary = "查询差异工单")
    @GetMapping("/list")
    @PreAuthorize("@ss.hasPermission('haiyu:report:payment') and @ss.hasPermission('pay:order:query') and @ss.hasPermission('pay:refund:query')")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<List<ReconciliationWorkRespVO>> list(
            @RequestParam(defaultValue = "0") @PositiveOrZero long after,
            @RequestParam(required = false) @Positive Long batchId,
            @RequestParam(required = false) @Positive Long storeId) {
        return success(service.list(after, batchId, storeId).stream()
                .map(w -> new ReconciliationWorkRespVO(w.id(), w.storeId(), w.assignee(), w.status(), w.kind(),
                        w.amount(), w.trade(), w.number(), w.resolution(), w.ledger(), w.platform(), w.provider(),
                        w.bank(), w.currency(), w.batchId(), w.rowNo(), w.accountId(), w.day(), w.billType(),
                        w.lineNo(),
                        w.evidenceId(), w.latestOrder(), w.latestProvider(), w.latestBank(), w.latestCurrency(), w.latePlatform(),
                        w.latestProviderDifference(), w.latestBankDifference())).toList());
    }

    /** 申请核销差异。 */
    @Operation(summary = "申请核销差异")
    @PostMapping("/propose")
    @PreAuthorize("@ss.hasPermission('haiyu:report:payment') and @ss.hasPermission('pay:order:query') and @ss.hasPermission('pay:refund:query') and @ss.hasPermission('haiyu:finance:propose')")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> propose(@Valid @RequestBody ReconciliationReviewReqVO form) {
        service.propose(form.id(), form.reason());
        return success(true);
    }

    /** 复核差异处置。 */
    @Operation(summary = "复核差异处置")
    @PostMapping("/resolve")
    @PreAuthorize("@ss.hasPermission('haiyu:report:payment') and @ss.hasPermission('pay:order:query') and @ss.hasPermission('pay:refund:query') and @ss.hasPermission('haiyu:finance:resolve')")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> resolve(@Valid @RequestBody ReconciliationReviewReqVO form) {
        service.resolve(form.id(), form.reason());
        return success(true);
    }

    /** 追加已结批次的渠道补充证据。 */
    @Operation(summary = "追加已结批次的渠道补充证据")
    @PostMapping("/supplement")
    @PreAuthorize("@ss.hasPermission('haiyu:report:payment') and @ss.hasPermission('pay:order:query') and @ss.hasPermission('pay:refund:query') and @ss.hasPermission('haiyu:finance:import')")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<ReconciliationRespVO> supplement(@RequestParam("batchId") @Positive long batchId,
            @RequestParam("file") MultipartFile file) throws IOException {
        var result = service.supplement(batchId, file.getBytes());
        return success(new ReconciliationRespVO(result.batchId(), result.imported(), result.differences()));
    }
}
