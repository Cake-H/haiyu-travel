package cn.iocoder.yudao.module.haiyu.controller.admin.platform;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo.PlatformGrantReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo.PlatformGrantRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo.PlatformOverviewRespVO;
import cn.iocoder.yudao.module.haiyu.service.platform.PlatformOverviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 管理后台 - 平台经营。 */
@Tag(name = "管理后台 - 平台经营")
@RestController
@RequestMapping("/haiyu/platform")
@Validated
@RequiredArgsConstructor
public class PlatformOverviewController {

    private final PlatformOverviewService platform;

    /** 平台汇总。 */
    @GetMapping("/overview")
    @Operation(summary = "平台汇总")
    @PreAuthorize("@ss.hasRole('super_admin') and @ss.hasPermission('haiyu:platform:query')")
    public CommonResult<PlatformOverviewRespVO> overview() {
        return CommonResult.success(platform.overview());
    }

    /** 初始化指定租户业务配置。 */
    @PostMapping("/initialize-business")
    @Operation(summary = "初始化指定租户业务配置")
    @PreAuthorize("@ss.hasRole('super_admin') and @ss.hasPermission('haiyu:platform:update')")
    public CommonResult<Boolean> initializeBusiness(@RequestParam @Positive long tenantId) {
        platform.initializeBusiness(tenantId);
        return CommonResult.success(true);
    }

    /** 查询租户授权。 */
    @GetMapping("/grants")
    @Operation(summary = "查询租户授权")
    @PreAuthorize("@ss.hasRole('super_admin') and @ss.hasPermission('haiyu:platform:query')")
    public CommonResult<List<PlatformGrantRespVO>> grants(@RequestParam @Positive long tenantId) {
        return CommonResult.success(platform.grants(tenantId));
    }

    /** 更新租户授权。 */
    @PutMapping("/grants")
    @Operation(summary = "更新租户授权")
    @PreAuthorize("@ss.hasRole('super_admin') and @ss.hasPermission('haiyu:platform:update')")
    public CommonResult<Boolean> grant(@Valid @RequestBody PlatformGrantReqVO req) {
        platform.grant(req);
        return CommonResult.success(true);
    }
}
