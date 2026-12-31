package cn.iocoder.yudao.module.haiyu.service.operations;

import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.*;

import java.util.List;

/** 门店服务工单、交通违章与订单异常台账服务。 */
public interface OperationsDeskService {

    /** 查询授权门店的服务工单列表。 */
    List<StoreTicketRespVO> listTickets(long storeId, Integer status, long after);

    /** 分派或流转授权门店的服务工单状态。 */
    void processTicket(TicketProcessReqVO req);

    /** 查询授权门店的交通违章列表。 */
    List<StoreViolationRespVO> listViolations(long storeId, Integer status, long after);

    /** 登记授权门店车辆的交通违章记录。 */
    void createViolation(ViolationCreateReqVO req);

    /** 更新授权门店交通违章的处理状态或匹配订单。 */
    void updateViolationStatus(ViolationStatusReqVO req);

    /** 查询授权门店的订单异常台账列表。 */
    List<StoreIncidentRespVO> listIncidents(long storeId, Integer status, long after);
}
