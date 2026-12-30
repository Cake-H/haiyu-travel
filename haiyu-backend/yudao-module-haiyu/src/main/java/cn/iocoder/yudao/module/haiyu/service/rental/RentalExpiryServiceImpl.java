package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalExpiryMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalExpiryMapper.ExpiredOrder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 租约过期允许接管，业务执行期间以数据库行锁防止重复释放。 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RentalExpiryServiceImpl implements RentalExpiryService {

    private static final int MAX_ATTEMPTS = 8;

    private final RentalExpiryMapper mapper;
    private final RentalBookingService bookings;

    /** 领取事务独立提交，使异常退出也能计入尝试次数。 */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public String claim(long tenant, long order) {
        mapper.register(tenant, order);
        String token = UUID.randomUUID().toString();
        return mapper.claim(tenant, order, token, MAX_ATTEMPTS) == 1 ? token : null;
    }

    /** 第八次领取后进程退出时，下次接管只转人工，不再执行业务。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void execute(long tenant, ExpiredOrder row, String token) {
        Integer attempt = mapper.lockAttempt(tenant, row.id(), token);
        if (attempt == null) {
            return;
        }
        if (attempt <= MAX_ATTEMPTS) {
            bookings.expire(tenant, row.store(), row.id());
        } else {
            alert(tenant, row.id());
        }
        require(mapper.finish(tenant, row.id(), token, false, MAX_ATTEMPTS) == 1, "订单超时租约已变化");
    }

    /** 短事务退避，旧令牌不得重置新租约。 */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void retry(long tenant, long order, String token) {
        Integer attempt = mapper.lockAttempt(tenant, order, token);
        if (attempt == null) {
            return;
        }
        require(mapper.finish(tenant, order, token, true, MAX_ATTEMPTS) == 1, "订单超时租约已变化");
        if (attempt >= MAX_ATTEMPTS) {
            alert(tenant, order);
        }
    }

    /** 人工核对收款与占用后通过既有门店取消入口处置，保留状态流水。 */
    private void alert(long tenant, long order) {
        log.error("预订超时已达重试上限，待门店核对，租户 {} 订单 {}", tenant, order);
    }
}
