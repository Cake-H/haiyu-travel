package cn.iocoder.yudao.module.haiyu.service.fulfillment;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractDispatchApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.ContractDispatchMapper;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalOrderStateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 已归档合同生成待派任务，员工接单后才进入待取车。 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class ContractDispatchServiceImpl implements ContractDispatchApi {

    private final RentalOrderStateService stateService;
    private final ContractDispatchMapper mapper;

    /** 签约归档后创建作业任务，实际接单由员工操作驱动。 */
    @Override
    public void dispatch(long order) {
        require(!TenantContextHolder.isIgnore(), "履约归属无效");
        long tenant = TenantContextHolder.getRequiredTenantId();
        var rows = mapper.lockSigned(tenant, order);
        if (rows.isEmpty()) {
            return;
        }
        if (mapper.countTasks(tenant, order) == 0) {
            create(tenant, order, rows.get(0));
        }
    }

    /** 按订单和交接方向创建待分派任务。 */
    @Override
    public void create(long tenant, long order, int type) {
        require(!TenantContextHolder.isIgnore() && tenant == TenantContextHolder.getRequiredTenantId(), "履约归属无效");
        require(mapper.insertTask(UUID.randomUUID().toString(), type, tenant, order) == 1, "履约任务或流水写入失败");
    }

    /** 接单后校验任务与订单关系并推进履约。 */
    @Override
    public void accepted(long tenant, long task, long staff) {
        require(!TenantContextHolder.isIgnore() && tenant == TenantContextHolder.getRequiredTenantId(), "履约归属无效");
        var orders = mapper.lockAccepted(tenant, task);
        if (orders.isEmpty()) {
            return;
        }
        long order = orders.get(0);
        require(mapper.countArchived(tenant, order) == 1, "请先完成合同签署及归档");
        advance(tenant, order, 2, staff, "合同已归档，门店已接单");
    }

    /** 按原状态条件更新订单，同时记录作业人和原因。 */
    @Override
    public void advance(long tenant, long order, int before, long staff, String reason) {
        require(!TenantContextHolder.isIgnore() && tenant == TenantContextHolder.getRequiredTenantId(), "履约归属无效");
        stateService.advance(tenant, order, before, staff, reason);
    }

    /** 任务与交接码必须跟随主单取消一起提交。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void cancelTasks(long tenant, long order) {
        require(!TenantContextHolder.isIgnore() && tenant == TenantContextHolder.getRequiredTenantId(), "履约归属无效");
        mapper.cancelTasks(tenant, order);
        mapper.invalidateCodes(tenant, order);
    }

    /** 未派单时没有任务，已完成的取车记录不能改写。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void reschedule(long tenant, long order, long vehicle, LocalDateTime start, LocalDateTime end, int pickup) {
        require(!TenantContextHolder.isIgnore() && tenant == TenantContextHolder.getRequiredTenantId(), "履约归属无效");
        mapper.reschedule(vehicle, start, end, pickup, tenant, order);
        mapper.invalidateCodes(tenant, order);
    }

}
