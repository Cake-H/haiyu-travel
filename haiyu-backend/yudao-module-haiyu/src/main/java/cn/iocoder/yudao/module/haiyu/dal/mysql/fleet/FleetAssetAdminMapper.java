package cn.iocoder.yudao.module.haiyu.dal.mysql.fleet;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 车辆证照预警、二维码档案及 GPS 设备与定位数据访问。 */
@Mapper
public interface FleetAssetAdminMapper {

    List<VehicleDocRow> selectDocs(@Param("tenant") long tenant,
                                   @Param("storeId") long storeId,
                                   @Param("vehicleId") Long vehicleId,
                                   @Param("maxExpireDate") LocalDate maxExpireDate);

    int countStoreVehicle(@Param("tenant") long tenant, @Param("storeId") long storeId, @Param("vehicleId") long vehicleId);

    int insertDoc(@Param("tenant") long tenant, @Param("vehicleId") long vehicleId,
                  @Param("docType") int docType, @Param("docNo") String docNo,
                  @Param("fileId") Long fileId, @Param("issuedDate") LocalDate issuedDate,
                  @Param("expireDate") LocalDate expireDate, @Param("status") int status);

    int updateDoc(@Param("tenant") long tenant, @Param("storeId") long storeId,
                  @Param("id") long id, @Param("docType") int docType, @Param("docNo") String docNo,
                  @Param("fileId") Long fileId, @Param("issuedDate") LocalDate issuedDate,
                  @Param("expireDate") LocalDate expireDate, @Param("status") int status);

    int softDeleteDoc(@Param("tenant") long tenant, @Param("storeId") long storeId, @Param("id") long id);

    VehicleQrRow selectVehicleQr(@Param("tenant") long tenant, @Param("storeId") long storeId,
                                 @Param("vehicleId") long vehicleId);

    List<VehicleGpsRow> selectVehicleGps(@Param("tenant") long tenant, @Param("storeId") long storeId);

    Long selectGpsDeviceBySerial(@Param("tenant") long tenant, @Param("providerAccountId") long providerAccountId,
                                 @Param("serialNo") String serialNo);

    int countProviderAccount(@Param("tenant") long tenant, @Param("providerAccountId") long providerAccountId);

    int clearVehicleDeviceBinding(@Param("tenant") long tenant, @Param("vehicleId") long vehicleId);

    int bindExistingDevice(@Param("tenant") long tenant, @Param("deviceId") long deviceId,
                           @Param("vehicleId") long vehicleId);

    int insertDevice(@Param("tenant") long tenant, @Param("providerAccountId") long providerAccountId,
                     @Param("vehicleId") long vehicleId, @Param("serialNo") String serialNo);

    int unbindStoreVehicleDevice(@Param("tenant") long tenant, @Param("storeId") long storeId,
                                 @Param("vehicleId") long vehicleId);

    Long selectBoundDeviceId(@Param("tenant") long tenant, @Param("storeId") long storeId,
                             @Param("vehicleId") long vehicleId);

    int touchDeviceHeartbeat(@Param("tenant") long tenant, @Param("deviceId") long deviceId,
                             @Param("locatedAt") LocalDateTime locatedAt);

    int upsertVehicleLocation(@Param("tenant") long tenant, @Param("vehicleId") long vehicleId,
                              @Param("deviceId") long deviceId, @Param("storeId") long storeId,
                              @Param("locatedAt") LocalDateTime locatedAt,
                              @Param("latitude") BigDecimal latitude,
                              @Param("longitude") BigDecimal longitude,
                              @Param("locationStatus") int locationStatus);

    record VehicleDocRow(Long id, Long vehicleId, String plateNo, String vehicleCode,
                         Integer docType, String docNo, Long fileId,
                         LocalDate issuedDate, LocalDate expireDate, Integer status) {
    }

    record VehicleQrRow(Long vehicleId, String vehicleCode, String plateNo, String vin,
                        Long storeId, String storeName) {
    }

    record VehicleGpsRow(Long vehicleId, String vehicleCode, String plateNo, Integer vehicleStatus,
                         Long deviceId, Long providerAccountId, String serialNo,
                         Integer online, LocalDateTime lastHeartbeatAt,
                         BigDecimal latitude, BigDecimal longitude,
                         LocalDateTime locatedAt, Integer locationStatus) {
    }
}
