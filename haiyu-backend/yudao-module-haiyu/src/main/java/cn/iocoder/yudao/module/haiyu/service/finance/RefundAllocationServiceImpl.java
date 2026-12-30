package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.finance.RefundAllocationApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RefundAllocationMapper.Source;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RefundAllocationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.REFUND_ACCOUNT_INVALID;
import static cn.iocoder.yudao.module.haiyu.service.finance.FinanceValidation.require;

/** 调用方持有订单行锁。按原收款单分组，每条明细预留未退余额，不跨账户抵扣。 */
@Service
@RequiredArgsConstructor
public class RefundAllocationServiceImpl implements RefundAllocationApi {

    private static final int RENT = 1;
    private static final int EXTRA_SERVICE = 2;
    private static final int RENT_DEPOSIT = 3;
    private static final int VIOLATION_DEPOSIT = 4;

    private final RefundAllocationMapper mapper;

    private record Part(Source source, long amount) {}

    /** 按原收款记录拆分本次退款，已被其他申请预留的部分不能再次分配。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void request(OrderRef o, Long change, Long settlement,
                        Long staff, long rent, long deposits) {
        require(!TenantContextHolder.isIgnore() && TenantContextHolder.getRequiredTenantId() == o.tenant(), "退款租户不符");
        require((change == null) != (settlement == null) && rent >= 0 && deposits >= 0,
                "请核对退款来源");
        if (rent == 0 && deposits == 0) {
            return;
        }
        var sources = mapper.lockSources(o.tenant(), o.id(), o.store());
        Map<Long, List<Part>> groups = new LinkedHashMap<>();
        for (Source source : sources) {
            long available = source.amount() - source.reserved();
            require(available >= 0, "可退款余额异常");
            boolean rental = source.type() == RENT || source.type() == EXTRA_SERVICE;
            boolean deposit = source.type() == RENT_DEPOSIT || source.type() == VIOLATION_DEPOSIT;
            if ((!rental && !deposit) || deposit != (source.deposit() != null)) {
                throw exception(REFUND_ACCOUNT_INVALID);
            }
            long amount = Math.min(available, rental ? rent : deposits);
            if (amount == 0) {
                continue;
            }
            if (rental) {
                rent -= amount;
            } else {
                require(amount == source.amount(), "押金存在其他退款，请核对");
                deposits -= amount;
            }
            groups.computeIfAbsent(source.payment(), k -> new ArrayList<>()).add(new Part(source, amount));
        }
        require(rent == 0 && deposits == 0, "原支付明细未覆盖退款金额，请联系财务核对");
        for (var group : groups.values()) {
            Source first = group.get(0).source();
            long total = group.stream().mapToLong(Part::amount).reduce(0L, Math::addExact);
            var key = new RefundAllocationMapper.GeneratedKey();
            require(mapper.insertRequest(key, o.tenant(), UUID.randomUUID().toString(), first.payment(),
                    o.id(), o.store(), change, settlement, first.provider(), staff, total,
                    change == null ? "结算退差额" : "订单变更退款") == 1, "退款分项写入失败");
            long id = key.getId();
            for (Part part : group) {
                require(mapper.insertItem(o.tenant(), id, part.source().item(), part.amount()) == 1, "退款分项写入失败");
                if (part.source().deposit() != null) {
                    deposit(o, part, id);
                }
            }
        }
    }

    /** 从原始收款分项核对可用于退款的押金。 */
    private void deposit(OrderRef o, Part part, long refund) {
        require(mapper.reserveDeposit(o.tenant(), o.id(), part.source().deposit(), part.amount()) == 1, "押金正在处理");
        require(mapper.insertAction(o.tenant(), part.source().deposit(), refund, part.amount()) == 1, "退款分项写入失败");
    }
}
