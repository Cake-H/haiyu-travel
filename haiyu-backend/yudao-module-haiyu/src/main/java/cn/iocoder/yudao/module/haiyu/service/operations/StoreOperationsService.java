package cn.iocoder.yudao.module.haiyu.service.operations;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.StoreOrderRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.StoreStockRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.StoreVehicleRespVO;

import java.time.LocalDate;

/** 门店的只读运营台账。 */
public interface StoreOperationsService {

    /** 分页查询车辆。 */
    PageResult<StoreVehicleRespVO> vehicles(long storeId, int pageNo, int pageSize, Integer status);

    /** 分页查询库存。 */
    PageResult<StoreStockRespVO> stock(long storeId, int pageNo, int pageSize, Integer status, LocalDate stockDate);

    /** 分页查询订单。 */
    PageResult<StoreOrderRespVO> orders(long storeId, int pageNo, int pageSize, Integer status);
}
