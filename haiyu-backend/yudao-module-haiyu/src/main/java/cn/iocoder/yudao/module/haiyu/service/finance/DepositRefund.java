package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.SettlementPostingMapper;

import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.service.finance.FinanceValidation.require;

/** 由调用方锁单并核实门店，原收款项、退还动作和退款申请必须同事务登记。 */
record DepositRefund(long tenant, long order, long store, int type) {

    /** 结算时允许没有现金押金，人工退还则必须取得唯一原分项。 */
    Long reserve(SettlementPostingMapper mapper, Long staff, String reason, Long correction) {
        var deposits = mapper.lockDeposits(tenant, order, type);
        if (staff == null && deposits.isEmpty() && mapper.countHeld(tenant, order, type) == 0) {
            return null;
        }
        require(deposits.size() == 1, "原押金分项缺失或重复");
        var row = deposits.get(0);
        long amount = correction == null ? row.amount() : correction;
        require((correction == null || row.amount() == amount) && amount > 0, "无可退押金");
        var key = new SettlementPostingMapper.GeneratedKey();
        require(mapper.createRefund(key, tenant, UUID.randomUUID().toString(), row.paymentId(), order, store,
                row.provider(), amount, reason, staff) == 1, "押金退款登记失败");
        long refund = key.getId();
        require(mapper.insertRefundItem(tenant, refund, row.itemId(), amount) == 1
                && mapper.insertAction(tenant, UUID.randomUUID().toString(), row.id(), refund, amount) == 1
                && mapper.reserveDeposit(tenant, row.id()) == 1, "押金退回申请失败");
        return refund;
    }
}
