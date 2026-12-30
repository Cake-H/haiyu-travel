package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.module.haiyu.api.customer.StoreStaffApi;
import cn.iocoder.yudao.module.haiyu.api.rental.OrderAccessApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.OrderAccessMapper;
import cn.iocoder.yudao.module.haiyu.framework.security.MiniMemberContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 在同一条加锁语句中核对归属，防止列表查询之后任务被改派。 */
@Service
@RequiredArgsConstructor
public class OrderAccessServiceImpl implements OrderAccessApi {

    private final StoreStaffApi staffApi;
    private final OrderAccessMapper orders;

    /** 读取当前会员和员工授权，锁定仍在本人或分派范围内的订单。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public LockedOrder lock(Long store, String number) {
        return access(store, number, true);
    }

    /** 只读校验订单归属，供试算、历史记录与结算摘要等 GET 查询使用。 */
    @Override
    @Transactional(readOnly = true)
    public LockedOrder find(Long store, String number) {
        return access(store, number, false);
    }

    /** 按需加锁或只读核对订单可见范围。 */
    private LockedOrder access(Long store, String number, boolean lock) {
        var user = MiniMemberContext.require();
        Long assignee = null;
        if (store != null) {
            var staff = staffApi.current().orElseThrow(() -> exception(FORBIDDEN));
            if (staff.branches().stream().noneMatch(branch -> store.equals(branch.id()))) {
                throw exception(FORBIDDEN);
            }
            // 只有调度员可以略过分派限制，仍需满足上面的门店范围检查。
            if (!staff.dispatcher()) {
                assignee = staff.id();
            }
        }
        var order = lock
                ? orders.lockVisible(user.getTenantId(), number, user.getId(), store, assignee)
                : orders.selectVisible(user.getTenantId(), number, user.getId(), store, assignee);
        require(order != null, "订单不存在或无权操作");
        return order;
    }

    /** 只读定位订单后读取关联变更及渠道状态，不持有主单排他锁。 */
    @Override
    @Transactional(readOnly = true)
    public java.util.List<Change> history(Long store, String number) {
        var order = find(store, number);
        return orders.selectHistory(order.tenant(), order.id());
    }
}
