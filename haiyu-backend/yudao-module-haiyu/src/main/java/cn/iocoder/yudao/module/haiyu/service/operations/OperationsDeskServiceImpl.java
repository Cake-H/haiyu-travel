package cn.iocoder.yudao.module.haiyu.service.operations;

import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.*;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.operations.OperationsDeskMapper;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 维护授权门店下的工单流转、违章台账与异常查询。 */
@Service
@RequiredArgsConstructor
public class OperationsDeskServiceImpl implements OperationsDeskService {

    private final StoreService storeService;
    private final OperationsDeskMapper deskMapper;

    /** 按门店与状态查询服务工单。 */
    @Override
    public List<StoreTicketRespVO> listTickets(long storeId, Integer status, long after) {
        StoreDO store = storeService.getStore(storeId);
        return deskMapper.selectTickets(store.getTenantId(), storeId, status, Math.max(0L, after)).stream()
                .map(row -> new StoreTicketRespVO(row.id(), row.ticketNo(), row.customerId(), row.orderId(),
                        row.assigneeStaffId(), row.ticketType(), row.sourceType(), row.priority(),
                        row.subject(), row.description(), row.deadlineAt(), row.closedAt(),
                        row.status(), row.gmtCreate()))
                .toList();
    }

    /** 更新门店服务工单处理人与状态，结单自动写入 UTC 结单时间。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processTicket(TicketProcessReqVO req) {
        StoreDO store = storeService.getStore(req.storeId());
        Long assignee = req.assigneeStaffId() != null ? req.assigneeStaffId() : SecurityFrameworkUtils.getLoginUserId();
        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);
        if (deskMapper.updateTicketStatus(store.getTenantId(), req.storeId(), req.id(),
                req.status(), assignee, nowUtc) != 1) {
            throw invalidParamException("服务工单不存在或无权操作");
        }
    }

    /** 按门店与状态查询交通违章台账。 */
    @Override
    public List<StoreViolationRespVO> listViolations(long storeId, Integer status, long after) {
        StoreDO store = storeService.getStore(storeId);
        return deskMapper.selectViolations(store.getTenantId(), storeId, status, Math.max(0L, after)).stream()
                .map(row -> new StoreViolationRespVO(row.id(), row.violationNo(), row.externalRef(),
                        row.vehicleId(), row.plateNo(), row.orderId(), row.customerId(),
                        row.occurredAt(), row.deadlineAt(), row.locationDescription(),
                        row.violationDescription(), row.evidenceFileId(), row.fineCent(),
                        row.deductCent(), row.status(), row.gmtCreate()))
                .toList();
    }

    /** 校验车辆归属与可选订单归属后登记交通违章。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createViolation(ViolationCreateReqVO req) {
        StoreDO store = storeService.getStore(req.storeId());
        long tenant = store.getTenantId();
        String plateNo = deskMapper.selectStoreVehiclePlate(tenant, req.storeId(), req.vehicleId());
        if (plateNo == null || plateNo.isBlank()) {
            throw invalidParamException("车辆不存在或不属于当前门店");
        }
        Long customerId = resolveOrderCustomer(tenant, req.storeId(), req.orderId());
        int status = req.orderId() == null ? 1 : 2;
        String violationNo = "VIO" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        String externalRef = req.externalRef() == null || req.externalRef().isBlank() ? null : req.externalRef().trim();
        deskMapper.insertViolation(tenant, violationNo, externalRef, req.vehicleId(), plateNo, req.storeId(),
                req.orderId(), customerId, req.occurredAt(), req.deadlineAt(),
                req.locationDescription().trim(), req.violationDescription().trim(),
                req.evidenceFileId(), req.fineCent(), status);
    }

    /** 更新交通违章的处理状态及可选订单匹配关系。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateViolationStatus(ViolationStatusReqVO req) {
        StoreDO store = storeService.getStore(req.storeId());
        long tenant = store.getTenantId();
        Long customerId = resolveOrderCustomer(tenant, req.storeId(), req.orderId());
        if (deskMapper.updateViolationStatus(tenant, req.storeId(), req.id(),
                req.status(), req.orderId(), customerId) != 1) {
            throw invalidParamException("交通违章记录不存在或无权修改");
        }
    }

    /** 按门店与状态查询订单异常台账（异常结案统一走审核入口以保持自审回避）。 */
    @Override
    public List<StoreIncidentRespVO> listIncidents(long storeId, Integer status, long after) {
        StoreDO store = storeService.getStore(storeId);
        return deskMapper.selectIncidents(store.getTenantId(), storeId, status, Math.max(0L, after)).stream()
                .map(row -> new StoreIncidentRespVO(row.id(), row.incidentNo(), row.orderId(), row.vehicleId(),
                        row.customerId(), row.incidentType(), row.assigneeStaffId(), row.occurredAt(),
                        row.deadlineAt(), row.closedAt(), row.liabilityNote(), row.chargeCent(),
                        row.description(), row.status(), row.gmtCreate()))
                .toList();
    }

    /** 当指定关联订单时，核验订单归属并返回对应客户 ID，满足 ck_rent_violation_customer 约束。 */
    private Long resolveOrderCustomer(long tenant, long storeId, Long orderId) {
        if (orderId == null) {
            return null;
        }
        Long customerId = deskMapper.selectStoreOrderCustomer(tenant, storeId, orderId);
        if (customerId == null) {
            throw invalidParamException("所选订单不存在或不属于当前门店");
        }
        return customerId;
    }
}
