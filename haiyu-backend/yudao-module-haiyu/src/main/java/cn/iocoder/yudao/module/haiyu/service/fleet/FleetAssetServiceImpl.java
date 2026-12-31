package cn.iocoder.yudao.module.haiyu.service.fleet;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms;
import cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo.*;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fleet.FleetAssetAdminMapper;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 维护车辆证照预警、Excel 批量入库、车辆码及 GPS 绑定定位。 */
@Service
@RequiredArgsConstructor
public class FleetAssetServiceImpl implements FleetAssetService {

    private static final Pattern VIN_PATTERN = Pattern.compile("[A-HJ-NPR-Z0-9]{17}");
    private static final int DEFAULT_WARNING_DAYS = 30;

    private final StoreService storeService;
    private final FleetAssetAdminMapper assetMapper;
    private final RentalCatalog rentalCatalog;

    /** 查询授权门店下车辆证照及按门店当地自然日计算的到期预警级别。 */
    @Override
    public List<VehicleDocRespVO> listDocs(long storeId, Long vehicleId, Integer expiringDays) {
        StoreDO store = storeService.getStore(storeId);
        LocalDate storeToday = LocalDate.now(ZoneId.of(store.getTimeZone()));
        LocalDate maxExpire = expiringDays != null && expiringDays >= 0
                ? storeToday.plusDays(expiringDays) : null;
        return assetMapper.selectDocs(store.getTenantId(), storeId, vehicleId, maxExpire).stream()
                .map(row -> toDocResp(row, storeToday))
                .toList();
    }

    /** 校验车辆归属与证照有效期后保存车辆证照。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveDoc(VehicleDocSaveReqVO req) {
        StoreDO store = storeService.getStore(req.storeId());
        if (req.issuedDate() != null && req.issuedDate().isAfter(req.expireDate())) {
            throw invalidParamException("证照到期日期不能早于签发日期");
        }
        if (assetMapper.countStoreVehicle(store.getTenantId(), req.storeId(), req.vehicleId()) == 0) {
            throw invalidParamException("车辆不存在或不属于所选门店");
        }
        String docNo = req.docNo() == null || req.docNo().isBlank() ? null : req.docNo().trim();
        if (req.id() == null) {
            assetMapper.insertDoc(store.getTenantId(), req.vehicleId(), req.docType(), docNo,
                    req.fileId(), req.issuedDate(), req.expireDate(), req.status());
        } else {
            int updated = assetMapper.updateDoc(store.getTenantId(), req.storeId(), req.id(),
                    req.docType(), docNo, req.fileId(), req.issuedDate(), req.expireDate(), req.status());
            if (updated != 1) {
                throw invalidParamException("车辆证照记录不存在或无权修改");
            }
        }
    }

    /** 逻辑删除授权门店下的车辆证照记录。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteDoc(long storeId, long id) {
        StoreDO store = storeService.getStore(storeId);
        if (assetMapper.softDeleteDoc(store.getTenantId(), storeId, id) != 1) {
            throw invalidParamException("车辆证照记录不存在或已删除");
        }
    }

    /** 逐行校验并复用 RentalCatalog.addVehicle 入库，单行失败不影响其他合法车辆。 */
    @Override
    public VehicleImportRespVO importVehicles(long storeId, List<VehicleImportRowVO> rows) {
        StoreDO store = storeService.getStore(storeId);
        if (store.getStatus() != 1) {
            throw invalidParamException("当前门店未营业，无法批量导入车辆");
        }
        List<VehicleImportRowVO> safeRows = rows == null ? List.of() : rows;
        int created = 0;
        List<VehicleImportRespVO.FailureRow> failures = new ArrayList<>();
        for (int i = 0; i < safeRows.size(); i++) {
            int rowNo = i + 2;
            VehicleImportRowVO row = safeRows.get(i);
            String plate = row == null || row.getPlateNo() == null ? "" : row.getPlateNo().trim().toUpperCase(Locale.ROOT);
            try {
                RentalForms.Vehicle form = toVehicleForm(storeId, row, plate);
                rentalCatalog.addVehicle(form);
                created++;
            } catch (ServiceException ex) {
                failures.add(new VehicleImportRespVO.FailureRow(rowNo, plate, ex.getMessage()));
            } catch (DataIntegrityViolationException ex) {
                failures.add(new VehicleImportRespVO.FailureRow(rowNo, plate, "车牌号或车架号已存在"));
            } catch (RuntimeException ex) {
                failures.add(new VehicleImportRespVO.FailureRow(rowNo, plate, "数据格式异常，请核对模板字段"));
            }
        }
        return new VehicleImportRespVO(safeRows.size(), created, failures);
    }

    /** 生成门店车辆二维码内容并对 VIN 做脱敏处理。 */
    @Override
    public VehicleQrCodeRespVO getVehicleQr(long storeId, long vehicleId) {
        StoreDO store = storeService.getStore(storeId);
        FleetAssetAdminMapper.VehicleQrRow row = assetMapper.selectVehicleQr(store.getTenantId(), storeId, vehicleId);
        if (row == null) {
            throw invalidParamException("车辆不存在或不属于当前门店");
        }
        String qrContent = "haiyu://vehicle?code=" + row.vehicleCode() + "&store=" + row.storeId();
        return new VehicleQrCodeRespVO(row.vehicleId(), row.vehicleCode(), row.plateNo(),
                maskVin(row.vin()), row.storeId(), row.storeName(), qrContent);
    }

    /** 查询授权门店下全部车辆的 GPS 设备绑定与最新定位信息。 */
    @Override
    public List<VehicleGpsRespVO> listGps(long storeId) {
        StoreDO store = storeService.getStore(storeId);
        return assetMapper.selectVehicleGps(store.getTenantId(), storeId).stream()
                .map(row -> new VehicleGpsRespVO(row.vehicleId(), row.vehicleCode(), row.plateNo(),
                        row.vehicleStatus(), row.deviceId(), row.providerAccountId(), row.serialNo(),
                        Integer.valueOf(1).equals(row.online()), row.lastHeartbeatAt(),
                        row.latitude(), row.longitude(), row.locatedAt(), row.locationStatus()))
                .toList();
    }

    /** 校验车辆与物联服务商账号后绑定或换绑 GPS 设备。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindGps(GpsBindReqVO req) {
        StoreDO store = storeService.getStore(req.storeId());
        long tenant = store.getTenantId();
        if (assetMapper.countStoreVehicle(tenant, req.storeId(), req.vehicleId()) == 0) {
            throw invalidParamException("车辆不存在或不属于所选门店");
        }
        if (assetMapper.countProviderAccount(tenant, req.providerAccountId()) == 0) {
            throw invalidParamException("物联供应商账号不存在或不属于当前企业");
        }
        String serial = req.serialNo().trim();
        assetMapper.clearVehicleDeviceBinding(tenant, req.vehicleId());
        Long existingDeviceId = assetMapper.selectGpsDeviceBySerial(tenant, req.providerAccountId(), serial);
        if (existingDeviceId != null) {
            assetMapper.bindExistingDevice(tenant, existingDeviceId, req.vehicleId());
        } else {
            assetMapper.insertDevice(tenant, req.providerAccountId(), req.vehicleId(), serial);
        }
    }

    /** 解除授权门店指定车辆当前绑定的 GPS 设备。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unbindGps(long storeId, long vehicleId) {
        StoreDO store = storeService.getStore(storeId);
        if (assetMapper.unbindStoreVehicleDevice(store.getTenantId(), storeId, vehicleId) == 0) {
            throw invalidParamException("该车辆当前未绑定有效 GPS 设备");
        }
    }

    /** 更新已绑定 GPS 设备的心跳时间并写入车辆最新脱敏定位点位。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reportLocation(GpsLocationReportReqVO req) {
        StoreDO store = storeService.getStore(req.storeId());
        long tenant = store.getTenantId();
        Long deviceId = assetMapper.selectBoundDeviceId(tenant, req.storeId(), req.vehicleId());
        if (deviceId == null) {
            throw invalidParamException("请先为该车辆绑定 GPS 设备");
        }
        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);
        BigDecimal lat = req.latitude().setScale(6, RoundingMode.HALF_UP);
        BigDecimal lng = req.longitude().setScale(6, RoundingMode.HALF_UP);
        int status = req.locationStatus() == null ? 1 : req.locationStatus();
        assetMapper.touchDeviceHeartbeat(tenant, deviceId, nowUtc);
        assetMapper.upsertVehicleLocation(tenant, req.vehicleId(), deviceId, req.storeId(), nowUtc, lat, lng, status);
    }

    /** 将数据库证照行转换为带剩余天数和预警级别的响应对象。 */
    private VehicleDocRespVO toDocResp(FleetAssetAdminMapper.VehicleDocRow row, LocalDate storeToday) {
        Long daysLeft = row.expireDate() == null ? null : ChronoUnit.DAYS.between(storeToday, row.expireDate());
        String alertLevel = "NORMAL";
        if (daysLeft != null) {
            if (daysLeft < 0) {
                alertLevel = "EXPIRED";
            } else if (daysLeft <= DEFAULT_WARNING_DAYS) {
                alertLevel = "WARNING";
            }
        }
        return new VehicleDocRespVO(row.id(), row.vehicleId(), row.plateNo(), row.vehicleCode(),
                row.docType(), row.docNo(), row.fileId(), row.issuedDate(), row.expireDate(),
                row.status(), daysLeft, alertLevel);
    }

    /** 校验单行 Excel 数据并组装标准车辆入库命令。 */
    private RentalForms.Vehicle toVehicleForm(long storeId, VehicleImportRowVO row, String plate) {
        if (row == null || row.getSpuId() == null || row.getSpuId() <= 0) {
            throw invalidParamException("车型商品 SPU ID 不能为空且须为正整数");
        }
        if (plate.isEmpty() || plate.length() > 12) {
            throw invalidParamException("车牌号不能为空且不超过 12 位");
        }
        String vin = row.getVin() == null ? "" : row.getVin().trim().toUpperCase(Locale.ROOT);
        if (!VIN_PATTERN.matcher(vin).matches()) {
            throw invalidParamException("车架号须为 17 位标准 VIN（不含 I/O/Q）");
        }
        int seats = row.getSeats() == null ? 5 : row.getSeats();
        int gearbox = row.getGearbox() == null ? 2 : row.getGearbox();
        int energy = row.getEnergy() == null ? 1 : row.getEnergy();
        String licenseClass = row.getLicenseClass() == null || row.getLicenseClass().isBlank()
                ? "C1" : row.getLicenseClass().trim().toUpperCase(Locale.ROOT);
        if (seats < 1 || seats > 99 || gearbox < 1 || gearbox > 2 || energy < 1 || energy > 3 || licenseClass.length() > 12) {
            throw invalidParamException("座位、变速箱、能源类型或准驾类别超出合法范围");
        }
        return new RentalForms.Vehicle(storeId, row.getSpuId(), plate, vin, seats, gearbox, energy, licenseClass);
    }

    /** 对 17 位车架号中间 9 位做脱敏处理。 */
    private String maskVin(String vin) {
        if (vin == null || vin.length() < 8) {
            return "****";
        }
        return vin.substring(0, 4) + "*********" + vin.substring(vin.length() - 4);
    }
}
