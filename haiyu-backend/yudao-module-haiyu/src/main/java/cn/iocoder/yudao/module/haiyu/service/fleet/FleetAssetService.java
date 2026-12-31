package cn.iocoder.yudao.module.haiyu.service.fleet;

import cn.iocoder.yudao.module.haiyu.controller.admin.fleet.vo.*;

import java.util.List;

/** 车辆证照预警、批量入库、车辆二维码及 GPS 绑定定位服务。 */
public interface FleetAssetService {

    /** 查询门店车辆证照列表及到期预警状态。 */
    List<VehicleDocRespVO> listDocs(long storeId, Long vehicleId, Integer expiringDays);

    /** 新增或修改门店车辆证照记录。 */
    void saveDoc(VehicleDocSaveReqVO req);

    /** 逻辑删除门店车辆证照记录。 */
    void deleteDoc(long storeId, long id);

    /** 按 Excel 行数据批量导入门店车辆并返回成功及失败明细。 */
    VehicleImportRespVO importVehicles(long storeId, List<VehicleImportRowVO> rows);

    /** 生成门店指定车辆的二维码核验载荷。 */
    VehicleQrCodeRespVO getVehicleQr(long storeId, long vehicleId);

    /** 查询门店车辆的 GPS 设备绑定与最新定位信息。 */
    List<VehicleGpsRespVO> listGps(long storeId);

    /** 为门店车辆绑定或换绑 GPS 设备。 */
    void bindGps(GpsBindReqVO req);

    /** 解绑门店车辆当前绑定的 GPS 设备。 */
    void unbindGps(long storeId, long vehicleId);

    /** 记录或校准车辆最新 GPS 心跳与脱敏定位点位。 */
    void reportLocation(GpsLocationReportReqVO req);
}
