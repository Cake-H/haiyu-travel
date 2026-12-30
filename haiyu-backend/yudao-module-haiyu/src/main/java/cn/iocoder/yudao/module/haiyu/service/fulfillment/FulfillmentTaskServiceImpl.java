package cn.iocoder.yudao.module.haiyu.service.fulfillment;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractDispatchApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.FulfillmentTaskApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.FulfillmentTaskMapper.Assignment;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.FulfillmentTaskMapper;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalOrderStateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 任务状态只允许从待派单或待接单进入执行中，操作和流水同事务。 */
@Service
@RequiredArgsConstructor
public class FulfillmentTaskServiceImpl implements FulfillmentTaskApi {

    private final RentalOrderStateService stateService;
    private final CustomerAccessApi access;
    private final RentalOrderQueryApi orders;
    private final ContractDispatchApi dispatch;
    private final FulfillmentTaskMapper mapper;

    /** 普通员工只查看已分配任务，调度员按门店查看。 */
    @Override
    public List<Task> tasks(long store) {
        var staff = access.requireStaff(store);
        return mapper.selectTasks(TenantContextHolder.getRequiredTenantId(), store, staff.dispatcher(), staff.id()).stream()
                .map(row -> new Task(row.id(), row.number(), row.type(), row.status(),
                RentalOrderQueryApi.local(row.plan(), row.zone()),
                row.status() == 1 && staff.dispatcher() || row.status() == 2 && Long.valueOf(staff.id()).equals(row.assignee()),
                row.status() == 3 && Long.valueOf(staff.id()).equals(row.assignee()),
                staff.dispatcher() && row.status() < 3, row.assignee())).toList();
    }

    /** 读取仍在当班且具备作业权限的候选人员。 */
    @Override
    public List<CustomerAccessApi.Operator> operators(long store) {
        require(access.requireStaff(store).dispatcher(), "需要门店调度权限");
        return access.onDuty(store);
    }

    /** 分派时重新检查候选员工是否仍可服务当前门店。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assign(long store, long task, Long previous, long employee) {
        var staff = access.requireStaff(store);
        require(staff.dispatcher(), "需要门店调度权限");
        long tenant = TenantContextHolder.getRequiredTenantId();
        var rows = mapper.lockAssignment(tenant, store, task);
        require(rows.size() == 1, "任务已接单或不属于本店");
        Assignment current = rows.get(0);

        // 重复分派给同一员工时直接返回，其他操作必须校验原负责人是否已变更。
        if (Long.valueOf(employee).equals(current.assignee())) {
            return;
        }
        require(java.util.Objects.equals(current.assignee(), previous), "负责人已变更，请刷新任务");
        require(access.onDuty(store).stream().anyMatch(candidate -> candidate.id() == employee),
                "请选择本店有权限的当班员工");
        mapper.assign(employee, tenant, store, task);
        mapper.insertAssignment(tenant, task, staff.id(), previous, employee, current.status(),
                previous == null ? "派单" : "转派");
    }

    /** 接单按任务当前状态更新，避免重复推进订单。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void accept(long store, long task) {
        var staff = access.requireStaff(store);
        long tenant = TenantContextHolder.getRequiredTenantId();
        var states = mapper.lockAcceptable(tenant, store, task, staff.dispatcher(), staff.id());
        require(states.size() == 1, "任务已变更或无权接单");
        int before = states.get(0);
        if (before == 3) {
            return;
        }
        mapper.accept(staff.id(), tenant, store, task);
        mapper.insertAcceptance(tenant, task, staff.id(), before == 1 ? null : staff.id(), before);
        dispatch.accepted(tenant, task, staff.id());
    }

    /** 列出当前门店作业可选车辆。 */
    @Override
    public List<Vehicle> vehicles(long store) {
        require(access.requireStaff(store).fleet(), "没有车辆查询权限");
        return mapper.selectVehicles(TenantContextHolder.getRequiredTenantId(), store).stream()
                .map(row -> new Vehicle(row.id(), row.plate(), row.status(), row.model(), row.mileage())).toList();
    }

    /** 按员工与订单归属登记异常及处理说明。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incident(long store, String number, int type, String note) {
        var staff = access.requireStaff(store);
        long tenant = TenantContextHolder.getRequiredTenantId();
        var visible = orders.list(store, number, null, 1);
        require(visible.size() == 1, "订单不存在或无权操作");
        long id = visible.get(0).id();
        var ids = mapper.lockOrder(tenant, id, store);
        require(!ids.isEmpty(), "仅履约中的订单可登记异常");
        var duplicates = mapper.selectIncident(tenant, id, type, note);
        if (!duplicates.isEmpty()) {
            return;
        }
        mapper.insertIncident(UUID.randomUUID().toString(), type, staff.id(), note, tenant, id);
        stateService.incident(tenant, id, staff.id());
    }
}
