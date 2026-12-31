package cn.iocoder.yudao.module.haiyu.controller.admin.fleet;

import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.excel.core.util.ExcelUtils;
import cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo.*;
import cn.iocoder.yudao.module.haiyu.service.fleet.FleetAssetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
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

import static cn.iocoder.yudao.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 管理后台 - 车辆证照预警、批量导入、二维码与 GPS 设备管理。 */
@Tag(name = "管理后台 - 海域车辆资产与 GPS 管理")
@RestController
@RequestMapping("/haiyu/fleet")
@Validated
@RequiredArgsConstructor
public class FleetAssetController {

    private static final int MAX_IMPORT_ROWS = 500;

    private final FleetAssetService fleetAssetService;

    /** 查询门店车辆证照与到期预警列表。 */
    @Operation(summary = "查询门店车辆证照与到期预警")
    @GetMapping("/doc/list")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:fleet')")
    public CommonResult<List<VehicleDocRespVO>> listDocs(
            @RequestParam @Positive long storeId,
            @RequestParam(required = false) @Positive Long vehicleId,
            @RequestParam(required = false) @PositiveOrZero Integer expiringDays) {
        return success(fleetAssetService.listDocs(storeId, vehicleId, expiringDays));
    }

    /** 保存车辆证照档案。 */
    @Operation(summary = "保存车辆证照档案")
    @PostMapping("/doc/save")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:fleet') and @ss.hasPermission('rental:fleet:create')")
    public CommonResult<Boolean> saveDoc(@Valid @RequestBody VehicleDocSaveReqVO req) {
        fleetAssetService.saveDoc(req);
        return success(true);
    }

    /** 删除车辆证照档案。 */
    @Operation(summary = "删除车辆证照档案")
    @DeleteMapping("/doc/delete")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:fleet') and @ss.hasPermission('rental:fleet:create')")
    public CommonResult<Boolean> deleteDoc(@RequestParam @Positive long storeId,
                                           @RequestParam @Positive long id) {
        fleetAssetService.deleteDoc(storeId, id);
        return success(true);
    }

    /** 下载车辆批量导入 Excel 模板。 */
    @Operation(summary = "下载车辆批量导入模板")
    @GetMapping("/vehicle/import-template")
    @PreAuthorize("@ss.hasPermission('rental:fleet:create')")
    @ApiAccessLog(operateType = EXPORT)
    public void importTemplate(HttpServletResponse response) throws IOException {
        List<VehicleImportRowVO> sample = List.of(
                new VehicleImportRowVO(1L, "琼A88888", "LSVAM4187C2184847", 5, 2, 1, "C1")
        );
        ExcelUtils.write(response, "车辆批量导入模板.xlsx", "车辆导入模板", VehicleImportRowVO.class, sample);
    }

    /** 批量导入门店车辆 Excel。 */
    @Operation(summary = "批量导入门店车辆 Excel")
    @PostMapping("/vehicle/import")
    @PreAuthorize("@ss.hasPermission('rental:fleet:create') and @ss.hasPermission('product:spu:query')")
    public CommonResult<VehicleImportRespVO> importVehicles(@RequestParam @Positive long storeId,
                                                            @RequestParam("file") MultipartFile file) throws IOException {
        List<VehicleImportRowVO> rows = ExcelUtils.read(file, VehicleImportRowVO.class, MAX_IMPORT_ROWS);
        return success(fleetAssetService.importVehicles(storeId, rows));
    }

    /** 获取车辆二维码核验载荷。 */
    @Operation(summary = "获取车辆二维码核验载荷")
    @GetMapping("/vehicle/qrcode")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:fleet')")
    public CommonResult<VehicleQrCodeRespVO> getVehicleQr(@RequestParam @Positive long storeId,
                                                          @RequestParam @Positive long vehicleId) {
        return success(fleetAssetService.getVehicleQr(storeId, vehicleId));
    }

    /** 查询门店车辆 GPS 设备与定位状态。 */
    @Operation(summary = "查询门店车辆 GPS 设备与定位状态")
    @GetMapping("/gps/list")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:fleet')")
    public CommonResult<List<VehicleGpsRespVO>> listGps(@RequestParam @Positive long storeId) {
        return success(fleetAssetService.listGps(storeId));
    }

    /** 绑定或换绑车辆 GPS 设备。 */
    @Operation(summary = "绑定车辆 GPS 设备")
    @PostMapping("/gps/bind")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:fleet') and @ss.hasPermission('rental:fleet:create')")
    public CommonResult<Boolean> bindGps(@Valid @RequestBody GpsBindReqVO req) {
        fleetAssetService.bindGps(req);
        return success(true);
    }

    /** 解绑车辆 GPS 设备。 */
    @Operation(summary = "解绑车辆 GPS 设备")
    @PostMapping("/gps/unbind")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:fleet') and @ss.hasPermission('rental:fleet:create')")
    public CommonResult<Boolean> unbindGps(@RequestParam @Positive long storeId,
                                           @RequestParam @Positive long vehicleId) {
        fleetAssetService.unbindGps(storeId, vehicleId);
        return success(true);
    }

    /** 上报或校准车辆最新 GPS 定位。 */
    @Operation(summary = "上报或校准车辆最新 GPS 定位")
    @PostMapping("/gps/location")
    @PreAuthorize("@ss.hasPermission('haiyu:operations:fleet') and @ss.hasPermission('rental:fleet:create')")
    public CommonResult<Boolean> reportLocation(@Valid @RequestBody GpsLocationReportReqVO req) {
        fleetAssetService.reportLocation(req);
        return success(true);
    }
}
