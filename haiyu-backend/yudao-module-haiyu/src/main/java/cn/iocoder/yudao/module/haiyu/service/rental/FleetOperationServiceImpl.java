package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateEvidenceApi;
import cn.iocoder.yudao.module.haiyu.api.rental.FleetOperationApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.FleetOperationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 登记故障、整备、维修和钥匙领还。 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class FleetOperationServiceImpl implements FleetOperationApi {

    private final FleetOperationMapper mapper;
    private final CustomerAccessApi access;
    private final PrivateEvidenceApi files;
    private final FleetVehicleService vehicles;

    /** 读取指定车辆的故障和停运记录。 */
    @Override
    @Transactional(readOnly = true)
    public List<Fault> faults(long store, long vehicle) {
        vehicles.staff(store);
        long tenant = access.account().tenant();
        require(mapper.countVehicle(tenant, store, vehicle) == 1, "车辆不属于本店");
        return mapper.selectFaults(tenant, store, vehicle).stream()
                .map(row -> new Fault(row.id(), row.category(), row.status(), row.notes(),
                row.suspended(), row.minutes())).toList();
    }

    /** 核对故障归属并完成维修处理。 */
    @Override
    public void maintain(Maintenance form) {
        long tenant = access.account().tenant();
        var employee = vehicles.staff(form.storeId());
        vehicles.lock(tenant, form.storeId(), form.vehicleId());
        require(mapper.maintain(employee.id(), tenant, form.storeId(), form.vehicleId(), form.id(), employee.dispatcher()) == 1, "请核对维修负责人和停运状态");
    }

    /** 登记故障或保养，关联凭证和停运库存。 */
    @Override
    public void register(RecordForm form) {
        var user = access.account();
        long tenant = user.tenant();
        long store = form.storeId();
        long vehicle = form.vehicleId();
        long actor = vehicles.staff(store).id();
        int status = vehicles.lock(tenant, store, vehicle);
        String digest = actor + ":" + vehicle + ":" + form.nonce();
        if ("SERVICE".equals(form.category())) {
            if (!mapper.selectInspection(tenant, digest).isEmpty()) {
                return;
            }
            require(status == 3 && form.clean() && form.energy() && form.safe(), "需逐项确认整备完成");
            var jobs = mapper.lockInspection(tenant, store, vehicle);
            require(jobs.size() == 1, "请核对整备计划");
            long id = jobs.get(0);
            mapper.completeInspection(actor, form.notes(), digest, tenant, id);
            files.attach(tenant, user.member(), form.photo(), "INSPECTION", id, "SERVICE");
            vehicles.move(tenant, store, vehicle, actor, 3, 1, "INSPECTION", id, "完成整备");
            return;
        }
        if (!mapper.selectFault(tenant, digest).isEmpty()) {
            return;
        }
        require(status != 6 && (!form.suspend() || status == 1 || status == 3), "当前车辆状态不可停运，请登记异常");
        if (form.suspend()) {
            require(mapper.lockTransfers(tenant, vehicle).isEmpty(), "车辆存在待处理或已审批调拨，请先处理调拨单");
            require(mapper.lockActiveBookings(tenant, vehicle).isEmpty(), "停运时段存在未履约订单，请先处理车辆占用");
        }
        var faultKey = new FleetOperationMapper.GeneratedKey();
        mapper.insertFault(tenant, vehicle, store, actor, form.category(), form.suspend() ? 2 : 1, form.notes(),
                form.suspend(), digest, faultKey);
        long id = faultKey.getId();
        files.attach(tenant, user.member(), form.photo(), "FAULT", id, "REPORT");
        if (form.suspend()) {
            vehicles.move(tenant, store, vehicle, actor, status, 4, "FAULT", id, form.notes());
            vehicles.block(tenant, store, vehicle, id, 2);
        }
    }

    /** 仅调度员可恢复停运车辆，恢复前须核对维修记录。 */
    @Override
    public void restore(Vehicle form) {
        var operator = vehicles.staff(form.storeId());
        long tenant = access.account().tenant();
        long vehicle = form.vehicleId();
        require(operator.dispatcher() && vehicles.lock(tenant, form.storeId(), vehicle) == 4, "需由调度员恢复停运车辆");
        var jobs = mapper.lockRepair(tenant, form.storeId(), vehicle);
        require(jobs.size() == 1, "请核对维修记录");
        long id = jobs.get(0);
        mapper.finishRepair(operator.id(), tenant, id);
        vehicles.release(tenant, vehicle, 2, id);
        int next = mapper.selectPendingInspection(tenant, vehicle).isEmpty() ? 1 : 3;
        vehicles.move(tenant, form.storeId(), vehicle, operator.id(), 4, next, "FAULT", id, "维修完成");
    }

    /** 按车辆和钥匙码校验当前领用状态，防止重复领还。 */
    @Override
    public void key(Key form) {
        var actor = vehicles.staff(form.storeId());
        long tenant = access.account().tenant();
        require(vehicles.lock(tenant, form.storeId(), form.vehicleId()) < 5 || !form.issue(), "车辆已停用");
        var keys = mapper.lockKey(tenant, form.vehicleId(), form.code(), form.issue() ? 1 : 2);
        require(keys.size() == 1, "请核对车辆、钥匙码和领用状态");
        long key = keys.get(0);
        if (form.issue()) {
            mapper.insertUsage(tenant, key, form.storeId(), actor.id(), form.deposit());
        } else {
            require(mapper.returnKey(actor.id(), tenant, key, form.storeId(), actor.dispatcher()) == 1, "请由领用人或调度归还");
        }
        mapper.updateKey(form.issue() ? 2 : 1, tenant, key);
    }
}
