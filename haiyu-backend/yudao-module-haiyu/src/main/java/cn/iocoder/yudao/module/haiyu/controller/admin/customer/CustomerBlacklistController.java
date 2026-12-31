package cn.iocoder.yudao.module.haiyu.controller.admin.customer;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo.CustomerBlacklistCreateReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo.CustomerBlacklistLiftReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo.CustomerBlacklistRespVO;
import cn.iocoder.yudao.module.haiyu.service.customer.CustomerBlacklistService;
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

/** 管理后台 - 客户风控黑名单管理。 */
@Tag(name = "管理后台 - 客户风控黑名单")
@RestController
@RequestMapping("/haiyu/customer/blacklist")
@Validated
@RequiredArgsConstructor
public class CustomerBlacklistController {

    private final CustomerBlacklistService blacklistService;

    /** 查询企业客户黑名单列表。 */
    @Operation(summary = "查询企业客户黑名单列表")
    @GetMapping("/list")
    @PreAuthorize("@ss.hasPermission('haiyu:customer:blacklist-query')")
    public CommonResult<List<CustomerBlacklistRespVO>> list(
            @RequestParam(required = false) @Positive Long customerId,
            @RequestParam(defaultValue = "false") Boolean activeOnly,
            @RequestParam(required = false) String reasonCode,
            @RequestParam(defaultValue = "0") @PositiveOrZero long after) {
        return success(blacklistService.list(customerId, activeOnly, reasonCode, after));
    }

    /** 登记客户黑名单限制。 */
    @Operation(summary = "登记客户黑名单限制")
    @PostMapping("/create")
    @PreAuthorize("@ss.hasPermission('haiyu:customer:blacklist-update')")
    public CommonResult<Boolean> create(@Valid @RequestBody CustomerBlacklistCreateReqVO req) {
        blacklistService.create(req);
        return success(true);
    }

    /** 解除客户黑名单限制。 */
    @Operation(summary = "解除客户黑名单限制")
    @PutMapping("/lift")
    @PreAuthorize("@ss.hasPermission('haiyu:customer:blacklist-update')")
    public CommonResult<Boolean> lift(@Valid @RequestBody CustomerBlacklistLiftReqVO req) {
        blacklistService.lift(req);
        return success(true);
    }
}
