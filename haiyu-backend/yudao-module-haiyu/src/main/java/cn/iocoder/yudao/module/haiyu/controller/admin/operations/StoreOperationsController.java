package cn.iocoder.yudao.module.haiyu.controller.admin.operations;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.StoreOrderRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.StoreStockRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.StoreVehicleRespVO;
import cn.iocoder.yudao.module.haiyu.service.operations.StoreOperationsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 管理后台 - 门店运营。 */
@RestController
@RequestMapping("/haiyu/operations")
@Validated
@RequiredArgsConstructor
@Tag(name = "管理后台 - 门店运营")
public class StoreOperationsController {

    private final StoreOperationsService operations;

    /** 分页查询门店车辆。 */
    @Operation(summary = "分页查询门店车辆")
    @GetMapping("/vehicles")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:fleet')")
    public CommonResult<PageResult<StoreVehicleRespVO>> vehicles(@RequestParam @Positive long storeId,
            @RequestParam @Min(1) int pageNo, @RequestParam @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) @Min(1) @Max(6) Integer status) {
        return success(operations.vehicles(storeId, pageNo, pageSize, status));
    }

    /** 分页查询门店库存。 */
    @Operation(summary = "分页查询门店库存")
    @GetMapping("/stock")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:stock')")
    public CommonResult<PageResult<StoreStockRespVO>> stock(@RequestParam @Positive long storeId,
            @RequestParam @Min(1) int pageNo, @RequestParam @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) @Min(1) @Max(4) Integer status,
            @RequestParam @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate stockDate) {
        return success(operations.stock(storeId, pageNo, pageSize, status, stockDate));
    }

    /** 分页查询门店订单。 */
    @Operation(summary = "分页查询门店订单")
    @GetMapping("/orders")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:order')")
    public CommonResult<PageResult<StoreOrderRespVO>> orders(@RequestParam @Positive long storeId,
            @RequestParam @Min(1) int pageNo, @RequestParam @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) @Min(1) @Max(8) Integer status) {
        return success(operations.orders(storeId, pageNo, pageSize, status));
    }
}
