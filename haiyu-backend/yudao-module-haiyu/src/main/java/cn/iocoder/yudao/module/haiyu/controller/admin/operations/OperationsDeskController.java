package cn.iocoder.yudao.module.haiyu.controller.admin.operations;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.*;
import cn.iocoder.yudao.module.haiyu.service.operations.OperationsDeskService;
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

/** 管理后台 - 门店服务工单、交通违章与异常台账入口。 */
@Tag(name = "管理后台 - 海域工单、违章与异常台账")
@RestController
@RequestMapping("/haiyu/operations")
@Validated
@RequiredArgsConstructor
public class OperationsDeskController {

    private final OperationsDeskService deskService;

    /** 查询门店服务工单列表。 */
    @Operation(summary = "查询门店服务工单列表")
    @GetMapping("/tickets")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:order')")
    public CommonResult<List<StoreTicketRespVO>> tickets(
            @RequestParam @Positive long storeId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "0") @PositiveOrZero long after) {
        return success(deskService.listTickets(storeId, status, after));
    }

    /** 处置或流转门店服务工单。 */
    @Operation(summary = "处置或流转门店服务工单")
    @PostMapping("/tickets/process")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:order') and @ss.hasPermission('haiyu:review:operate')")
    public CommonResult<Boolean> processTicket(@Valid @RequestBody TicketProcessReqVO req) {
        deskService.processTicket(req);
        return success(true);
    }

    /** 查询门店交通违章列表。 */
    @Operation(summary = "查询门店交通违章列表")
    @GetMapping("/violations")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:order')")
    public CommonResult<List<StoreViolationRespVO>> violations(
            @RequestParam @Positive long storeId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "0") @PositiveOrZero long after) {
        return success(deskService.listViolations(storeId, status, after));
    }

    /** 登记门店车辆交通违章。 */
    @Operation(summary = "登记门店车辆交通违章")
    @PostMapping("/violations/create")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:order') and @ss.hasPermission('haiyu:review:operate')")
    public CommonResult<Boolean> createViolation(@Valid @RequestBody ViolationCreateReqVO req) {
        deskService.createViolation(req);
        return success(true);
    }

    /** 更新交通违章处理状态。 */
    @Operation(summary = "更新交通违章处理状态")
    @PostMapping("/violations/status")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:order') and @ss.hasPermission('haiyu:review:operate')")
    public CommonResult<Boolean> updateViolationStatus(@Valid @RequestBody ViolationStatusReqVO req) {
        deskService.updateViolationStatus(req);
        return success(true);
    }

    /** 查询门店订单异常台账。 */
    @Operation(summary = "查询门店订单异常台账")
    @GetMapping("/incidents")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:order')")
    public CommonResult<List<StoreIncidentRespVO>> incidents(
            @RequestParam @Positive long storeId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "0") @PositiveOrZero long after) {
        return success(deskService.listIncidents(storeId, status, after));
    }
}
