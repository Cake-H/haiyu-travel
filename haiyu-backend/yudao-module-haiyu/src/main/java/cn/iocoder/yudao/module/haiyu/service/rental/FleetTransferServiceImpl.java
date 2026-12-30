package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.rental.FleetTransferApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.FleetOperationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 跨店调拨按审核、出库、入库分别校验门店与车辆状态。 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class FleetTransferServiceImpl implements FleetTransferApi {

    private static final int REQUESTED = 1;
    private static final int APPROVED = 2;
    private static final int DEPARTED = 3;
    private static final int RECEIVED = 4;
    private static final int REJECTED = 5;
    private static final int AVAILABLE = 1;
    private static final int IN_TRANSIT = 5;
    private static final int TRANSFER_BLOCK = 3;

    private final FleetOperationMapper mapper;
    private final CustomerAccessApi access;
    private final FleetVehicleService vehicles;

    /** 查看门店作为调入或调出方的调拨待办。 */
    @Override
    public List<Transfer> pending(long storeId) {
        vehicles.staff(storeId);
        return mapper.selectPending(access.account().tenant(), storeId).stream()
                .map(row -> new Transfer(row.id(), row.vehicle(), row.plate(), row.source(),
                row.destination(), row.status(), row.reason(), row.start(), row.end())).toList();
    }

    /** 校验调拨期限及目标门店后创建待审核记录。 */
    @Override
    public void apply(Application form) {
        long tenant = access.account().tenant();
        long actor = vehicles.staff(form.storeId()).id();
        require(form.start().isBefore(form.end()) && form.destination() != form.storeId(), "请核对调拨时间及门店");
        require(vehicles.lock(tenant, form.storeId(), form.vehicleId()) == AVAILABLE, "仅可调拨空闲车辆");
        require(mapper.lockTransfers(tenant, form.vehicleId()).isEmpty(), "该车已有调拨申请");
        require(mapper.insertTransfer(UUID.randomUUID().toString(), form.vehicleId(), form.storeId(), form.destination(), actor,
                form.start(), form.end(), form.reason(), tenant) == 1, "目标店不可用");
    }

    /** 按调拨前置状态检查当前门店和操作员，再推进到下一步。 */
    @Override
    public void process(Decision form) {
        long tenant = access.account().tenant();
        var actor = vehicles.staff(form.storeId());
        int next = form.next();
        var rows = mapper.lockTransfer(tenant, form.transferId());
        require(rows.size() == 1, "调拨记录不存在");
        var row = rows.get(0);

        // 接收由调入店处理，其余动作由调出店处理，同时核对调拨前置状态。
        require(form.storeId() == (next == RECEIVED ? row.destination() : row.source()) && row.status() == expectedStatus(next), "调拨状态或权限不符");
        long vehicle = row.vehicle();
        long id = form.transferId();
        if (next == APPROVED || next == REJECTED) {
            require(actor.dispatcher() && actor.id() != row.applicant(), "需其他调度员审核");
            require(mapper.reviewTransfer(next, actor.id(), tenant, id) == 1, "调拨申请已处理");
        } else if (next == DEPARTED) {
            require(vehicles.lock(tenant, row.source(), vehicle) == AVAILABLE
                    && mapper.lockActiveBookings(tenant, vehicle).isEmpty()
                    && mapper.lockOccupied(tenant, vehicle, mapper.stockDay(tenant, row.source())).isEmpty()
                    && mapper.lockIssuedKeys(tenant, vehicle).isEmpty(), "请先处理车辆占用或归还钥匙");
            vehicles.move(tenant, row.source(), vehicle, actor.id(), AVAILABLE, IN_TRANSIT, "TRANSFER", id, "调拨出库");
            vehicles.block(tenant, row.source(), vehicle, id, TRANSFER_BLOCK);
            require(mapper.depart(tenant, id) == 1, "调拨状态已变化");
        } else {
            require(vehicles.lock(tenant, row.source(), vehicle) == IN_TRANSIT, "车辆不在途");
            vehicles.release(tenant, vehicle, TRANSFER_BLOCK, id);
            vehicles.move(tenant, row.source(), vehicle, actor.id(), IN_TRANSIT, AVAILABLE, "TRANSFER", id, "调拨入库");
            require(mapper.updateStore(row.destination(), tenant, vehicle, row.source()) == 1, "车辆归属已变更");
            LocalDate srcDay = mapper.stockDay(tenant, row.source());
            LocalDate dstDay = mapper.stockDay(tenant, row.destination());
            LocalDate day = srcDay.isBefore(dstDay) ? srcDay : dstDay;
            int expected = mapper.lockFreeStock(tenant, row.source(), vehicle, day).size();
            require(mapper.transferStock(row.destination(), tenant, vehicle, row.source(), day) == expected,
                    "调拨库存已变化");
            mapper.initializeDestinationStock(tenant, row.destination(), vehicle, dstDay);
            require(mapper.receive(actor.id(), tenant, id) == 1, "调拨状态已变化");
        }
    }

    /** 调拨审核通过或驳回只接受新申请，出库和入库分别核验前一步。 */
    private int expectedStatus(int next) {
        return switch (next) {
            case APPROVED, REJECTED -> REQUESTED;
            case DEPARTED -> APPROVED;
            case RECEIVED -> DEPARTED;
            default -> throw cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil
                    .invalidParamException("无效的调拨操作");
        };
    }
}
