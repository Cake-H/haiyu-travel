package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import cn.iocoder.yudao.module.haiyu.service.mini.customer.MiniIdentityService;
import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.service.mini.integration.MiniProviderService;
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

/** 海域小程序 · 认证与履约。 */
@Tag(name = "海域小程序 · 认证与履约")
@RestController
@RequestMapping("/haiyu/mini/provider")
@RequiredArgsConstructor
@Validated
public class MiniProviderController {

    private final MiniProviderService service;
    private final MiniIdentityService identities;

    public record Rebind(@jakarta.validation.constraints.NotEmpty String code) {
    }

    /** 重新绑定微信身份。 */
    @Operation(summary = "重新绑定微信身份")
    @PostMapping("/rebind")
    @ApiAccessLog(requestEnable = false)
    public CommonResult<Boolean> rebind(@Valid @RequestBody Rebind form) {
        identities.rebind(form.code());
        return success(true);
    }

    /** 提交证件识别申请。 */
    @Operation(summary = "提交证件识别申请")
    @PostMapping("/identity")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<String> identity(@Valid @RequestBody MiniIdentityService.Identity form) {
        return success(identities.identity(form));
    }

    /** 查询服务申请进度和发票抬头。 */
    @Operation(summary = "查询服务申请进度和发票抬头")
    @GetMapping("/overview")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<MiniProviderService.Overview> overview() {
        return success(service.overview());
    }

    /** 确认个人证件信息。 */
    @Operation(summary = "确认个人证件信息")
    @PostMapping("/confirm")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> confirm(@Valid @RequestBody MiniIdentityService.Confirmation form) {
        identities.confirm(form);
        return success(true);
    }

    /** 申请信用免押。 */
    @Operation(summary = "申请信用免押")
    @PostMapping("/credit")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<String> credit(@Valid @RequestBody MiniProviderService.Order form) {
        return success(service.credit(form));
    }

    /** 发起合同签署。 */
    @Operation(summary = "发起合同签署")
    @PostMapping("/sign")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<String> sign(@Valid @RequestBody MiniProviderService.Sign form) {
        return success(service.sign(form));
    }

    /** 查询订单合同。 */
    @Operation(summary = "查询订单合同")
    @GetMapping("/contract")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<MiniProviderService.Contract> contract(
            @RequestParam @NotBlank @Size(max = 40) String number,
            
            @RequestParam(required = false) @Positive Long storeId) {
        return success(service.contract(number, storeId));
    }

    /** 保存发票抬头。 */
    @Operation(summary = "保存发票抬头")
    @PostMapping("/title")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Long> title(@Valid @RequestBody MiniProviderService.Title form) {
        return success(service.title(form));
    }

    /** 提交开票或重开申请。 */
    @Operation(summary = "提交开票或重开申请")
    @PostMapping("/invoice")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<String> invoice(@Valid @RequestBody MiniProviderService.Invoice form) {
        return success(service.invoice(form));
    }

    /** 查询订单发票记录。 */
    @Operation(summary = "查询订单发票记录")
    @GetMapping("/invoices")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<List<MiniProviderService.Bill>> invoices(@RequestParam @NotBlank String number) {
        return success(service.invoices(number));
    }
}
