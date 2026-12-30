package cn.iocoder.yudao.module.haiyu.controller.admin.provider;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Account;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Audit;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Provider;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderCatalog;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderCredentials;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 管理后台 - 海域第三方服务账号。 */
@Tag(name = "管理后台 - 海域第三方服务账号")
@RestController
@RequestMapping("/haiyu/provider")
@RequiredArgsConstructor
@Validated
public class ProviderAccountController {

    private final ProviderAccountService service;
    private final ObjectMapper objectMapper;

    public record CreateAccount(@NotNull Provider provider, String serviceType, @NotNull @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String accountCode) {}

    /** 查询可配置的服务与供应商。 */
    @Operation(summary = "查询可配置的服务与供应商")
    @GetMapping("/catalog")
    @PreAuthorize("@ss.hasPermission('haiyu:provider:query')")
    public CommonResult<List<ProviderCatalog.Entry>> catalog() {
        return success(ProviderCatalog.list());
    }

    /** 查询账号操作审计记录。 */
    @Operation(summary = "查询账号操作审计记录")
    @GetMapping("/audit")
    @PreAuthorize("@ss.hasPermission('haiyu:provider:query')")
    public CommonResult<List<Audit>> audit(@RequestParam @Positive long id) {
        return success(service.audit(id));
    }

    /** 分页查询企业服务账号。 */
    @Operation(summary = "分页查询企业服务账号")
    @GetMapping("/page")
    @PreAuthorize("@ss.hasPermission('haiyu:provider:query')")
    public CommonResult<PageResult<Account>> page(@RequestParam @Min(1) int pageNo,
                                                   @RequestParam @Min(1) @Max(100) int pageSize) {
        return success(service.page(pageNo, pageSize));
    }

    /** 创建企业服务账号。 */
    @Operation(summary = "创建企业服务账号")
    @PostMapping("/create")
    @PreAuthorize("@ss.hasPermission('haiyu:provider:create')")
    public CommonResult<Boolean> create(@Valid @RequestBody CreateAccount request) {
        service.create(request.provider(), request.accountCode(), request.serviceType());
        return success(true);
    }

    /** 轮换账号凭据。 */
    @Operation(summary = "轮换账号凭据")
    @PutMapping("/credential")
    @PreAuthorize("@ss.hasPermission('haiyu:provider:update')")
    @cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog(requestEnable = false, sanitizeKeys = {"apiKey","apiSecret","templateId","options"})
    public CommonResult<Boolean> rotate(@RequestParam @Positive long id,
            @RequestParam @Min(0) Integer version, @RequestBody String body) {
        ProviderCredentials credentials;
        try {
            credentials = objectMapper.readValue(body, ProviderCredentials.class);
        } catch (Exception ex) {
            throw cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException("凭据格式不正确");
        }
        service.rotate(id, credentials, version);
        return success(true);
    }

    /** 检查服务连接。 */
    @Operation(summary = "检查服务连接")
    @PostMapping("/verify")
    @PreAuthorize("@ss.hasPermission('haiyu:provider:update')")
    public CommonResult<String> verify(@RequestParam @Positive long id) {
        return success(service.verifyConnection(id));
    }

    /** 启用或停用服务账号。 */
    @Operation(summary = "启用或停用服务账号")
    @PutMapping("/status")
    @PreAuthorize("@ss.hasPermission('haiyu:provider:update')")
    public CommonResult<Boolean> status(@RequestParam @Positive long id, @RequestParam boolean enabled) {
        service.setEnabled(id, enabled);
        return success(true);
    }
}
