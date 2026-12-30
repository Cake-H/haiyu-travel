package cn.iocoder.yudao.module.haiyu.service.finance;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalPaymentApi;
import cn.iocoder.yudao.module.haiyu.api.finance.SettlementPostingApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalPaymentMapper.Bill;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalPaymentMapper.Receipt;
import cn.iocoder.yudao.module.haiyu.dal.mysql.finance.RentalPaymentMapper;
import cn.iocoder.yudao.module.haiyu.framework.security.MiniMemberContext;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalOrderStateService;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalStockService;
import cn.iocoder.yudao.module.pay.api.order.PayOrderApi;
import cn.iocoder.yudao.module.pay.api.order.dto.PayOrderCreateReqDTO;
import cn.iocoder.yudao.module.pay.enums.PayChannelEnum;
import cn.iocoder.yudao.module.pay.enums.order.PayOrderStatusEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderStatusEnum.CANCELLED;
import static cn.iocoder.yudao.module.haiyu.enums.rental.RentalOrderStatusEnum.UNPAID;
import static cn.iocoder.yudao.module.haiyu.service.finance.FinanceValidation.require;

/** 芋道支付负责渠道验签和查单，租赁侧按本地映射核对金额并分账。 */
@Service
@RequiredArgsConstructor
public class RentalPaymentServiceImpl implements RentalPaymentApi {

    private final RentalStockService stockService;
    private final RentalOrderStateService stateService;

    private static final int PAID = 3;
    private static final int CLOSED = 5;
    static final String APP = "haiyu-rental";
    static final String CHANNEL = PayChannelEnum.WX_LITE.getCode();
    private final PayOrderApi pay;
    private final RentalPaymentMapper mapper;
    private final SettlementPostingApi settlement;

    /** 先在本地准备待收款记录，渠道受理不等于收款成功。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public long prepare(String number, String merchant, String ip) {
        long tenant = MiniMemberContext.require().getTenantId();
        var bills = mapper.lockRent(tenant, number, MiniMemberContext.require().getId());
        require(bills.size() == 1, "未找到可支付的本人订单");
        Bill bill = bills.get(0);
        return create(bill, merchant, ip, null, null);
    }

    /** 锁定本人已确认的结算版本，仅为正差额创建收款单。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public long supplement(String number, String merchant, String ip) {
        var user = MiniMemberContext.require();
        var rows = mapper.lockSupplement(user.getTenantId(), number, user.getId());
        require(rows.size() == 1, "未找到本人已确认的待补结算单");
        return create(rows.get(0), merchant, ip, rows.get(0).supplementId(), null);
    }

    /** 复核变更版本、审核结果和协议状态，避免旧报价补款。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public long difference(
            String number,
            String merchant,
            String ip,
            int revision,
            String changeNo) {
        var user = MiniMemberContext.require();
        var bills = mapper.lockDifference(user.getTenantId(), number, user.getId(), revision, changeNo);
        require(bills.size() == 1, "变更未通过复核或版本已过期");
        return create(bills.get(0), merchant, ip, null, bills.get(0).supplementId());
    }

    /** 按收款用途复用在途支付单并拆分分项，分项总额必须与应收金额相等。 */
    private long create(
            Bill bill,
            String merchant,
            String ip,
            Long revision,
            Long change) {
        long tenant = MiniMemberContext.require().getTenantId();
        var accounts = mapper.selectAccounts(tenant, APP, merchant);
        require(accounts.size() == 1, "门店未开通微信支付");
        long provider = accounts.get(0);

        // 按渠道、结算版本及变更单查找在途收款，重复点击支付时复用原支付单。
        int total = Math.toIntExact(Math.addExact(bill.rent(), bill.deposit()));
        require(total > 0, "收款金额必须为正数");
        int active = mapper.countActive(tenant, bill.id(), revision, change);
        if (active > 0) {
            var existing = mapper.selectPending(bill.store(), total, tenant, bill.id(), provider, revision, change,
                    MiniMemberContext.require().getId(), LocalDateTime.now());
            if (active == 1 && existing.size() == 1 && mapper.validAllocation(tenant, existing.get(0))) {
                return existing.get(0);
            }
            // 若原待收款记录已过期但尚未收到关单回调，先查单确认未付并主动关单，避免客户永久无法重试支付。
            var expired = mapper.selectExpiredPending(tenant, bill.id(), revision, change);
            require(active == 1 && expired.size() == 1 && expired.get(0).payOrderId() != null,
                    "已有收款记录，请联系门店核对");
            long oldPayId = expired.get(0).payOrderId();
            var oldPayOrder = pay.getOrder(oldPayId);
            require(oldPayOrder != null, "原支付单状态异常，请联系门店核对");
            if (PayOrderStatusEnum.isWaiting(oldPayOrder.getStatus())) {
                pay.closeOrder(oldPayId);
                oldPayOrder = pay.getOrder(oldPayId);
            }
            require(oldPayOrder != null && PayOrderStatusEnum.isClosed(oldPayOrder.getStatus()),
                    "原支付单状态待确认，请稍后刷新或联系门店核对");
            require(mapper.closePayment(tenant, expired.get(0).id()) == 1, "原收款记录状态已变化");
        }
        String paymentNo = UUID.randomUUID().toString().replace("-", "");
        var request = new PayOrderCreateReqDTO();
        request.setAppKey(APP);
        request.setUserIp(ip);
        request.setUserId(MiniMemberContext.require().getId());
        request.setUserType(UserTypeEnum.MEMBER.getValue());
        request.setSubject(change != null ? "海域租车 · 变更补差" : revision == null ? "海域租车 · 租金及押金" : "海域租车 · 结算补差");
        request.setMerchantOrderId(paymentNo);
        request.setPrice(total);
        request.setExpireTime(bill.deadline().atOffset(ZoneOffset.UTC)
                .atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime());

        // 创建支付单只取得支付编号，不能在这里将订单置为已支付。
        long payId = pay.createOrder(request);
        var key = new RentalPaymentMapper.GeneratedKey();
        require(mapper.insertPayment(key, tenant, paymentNo, bill.id(), bill.store(), provider, total,
                bill.deadline(), payId, revision, change) == 1 && key.getId() != null, "收款记录创建失败");
        long id = key.getId();
        long extras = revision == null && change == null ? mapper.selectExtras(tenant, bill.id()) : 0L;
        require(extras <= bill.rent(), "增值服务金额异常");
        if (extras > 0) {
            require(mapper.insertExtraItem(tenant, id, extras) == 1, "增值服务分项创建失败");
        }
        if (bill.rent() > extras) {
            require(mapper.insertRentItem(tenant, id, bill.rent() - extras) == 1, "租金分项创建失败");
        }
        mapper.insertDepositItems(id, tenant, bill.id(), revision == null ? change : revision);
        long allocated = mapper.sumItems(tenant, id);
        require(allocated == total && mapper.validAllocation(tenant, payId), "押金明细与订单不一致");
        return payId;
    }

    /** 核对支付单归属、金额及状态后再推进订单，重复通知不得重复入账。 */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void sync(long payId, String number) {
        long tenant = TenantContextHolder.getRequiredTenantId();
        require(!TenantContextHolder.isIgnore(), "支付通知缺少租户");
        Long orderId = mapper.selectOrderId(tenant, payId, number);
        require(orderId != null, "收款单不存在");
        int orderStatus = stateService.lockStatus(tenant, orderId);
        var receipts = mapper.lockReceipt(tenant, payId, number);
        require(receipts.size() == 1, "收款单不存在");
        Receipt receipt = receipts.get(0);
        require(receipt.order() == orderId.longValue(), "收款归属已变更");
        // 在获取订单与收款行锁后读取 pay_order（配合 READ_COMMITTED），避免并发回调下 MVCC 旧快照误报冲突。
        var verified = pay.getOrder(payId);

        // 通知仅用于定位交易，商户单号和金额以支付模块回查结果与本地记录交叉核对。
        require(verified != null && Long.valueOf(payId).equals(verified.getId())
                && number.equals(verified.getMerchantOrderId()) && verified.getPrice() != null
                && verified.getPrice() == receipt.amount(), "支付记录核对失败");
        boolean closed = PayOrderStatusEnum.isClosed(verified.getStatus());
        require(mapper.matchesPayment(tenant, receipt.id(), verified.getChannelOrderNo(), closed),
                "支付渠道证据不符");
        if (receipt.status() == PAID) {
            require((PayOrderStatusEnum.isSuccess(verified.getStatus())
                    || PayOrderStatusEnum.REFUND.getStatus().equals(verified.getStatus()))
                    && receipt.trade() != null && receipt.trade().equals(verified.getChannelOrderNo())
                    && CHANNEL.equals(verified.getChannelCode()), "重复通知与入账流水冲突");
            return;
        }
        if (closed) {
            if (receipt.status() == CLOSED) {
                return;
            }
            require(mapper.closePayment(tenant, receipt.id()) == 1, "收款记录已变更");
            return;
        }
        require(PayOrderStatusEnum.isSuccess(verified.getStatus()) && CHANNEL.equals(verified.getChannelCode())
                && verified.getSuccessTime() != null && verified.getChannelOrderNo() != null
                && !verified.getChannelOrderNo().isBlank(), "支付尚未确认");
        LocalDateTime paid = WechatPaymentTime.successUtc(verified.getSuccessTime());
        require(mapper.sumItems(tenant, receipt.id()) == receipt.amount() && mapper.validAllocation(tenant, payId), "收款分项与支付金额不一致");
        require(mapper.insertLedger(paid, tenant, receipt.id()) > 0, "未生成收款流水");
        if (receipt.change() != null) {
            if (mapper.payChange(paid, verified.getChannelOrderNo(), tenant, receipt.id()) == 1) {
                return;
            }
            requestLateAuxRefund(tenant, receipt, orderStatus, paid, verified.getChannelOrderNo(),
                    "变更单已失效或收款已关闭，迟到补差待原路退款复核");
            return;
        }
        if (receipt.revision() != null) {
            if (receipt.status() == CLOSED || !mapper.isPayableSupplement(tenant, receipt.order(), receipt.revision())) {
                requestLateAuxRefund(tenant, receipt, orderStatus, paid, verified.getChannelOrderNo(),
                        "结算单已结清或收款已关闭，迟到补缴待原路退款复核");
                return;
            }
            settlement.paid(tenant, receipt.order(), receipt.revision(), receipt.amount());
            require(mapper.markPaid(paid, verified.getChannelOrderNo(), tenant, receipt.id()) == 1,
                    "收款记录已变更");
            return;
        }
        if (orderStatus == CANCELLED.getStatus() || (orderStatus == UNPAID.getStatus()
                && !stockService.confirm(tenant, receipt.order()))) {
            requestLateRefund(tenant, receipt, orderStatus, paid, verified.getChannelOrderNo());
            return;
        }
        stateService.paid(tenant, receipt.order(), receipt.amount());
        require(mapper.markPaid(paid, verified.getChannelOrderNo(), tenant, receipt.id()) == 1,
                "收款记录已变更");
        int count = mapper.recordDeposits(receipt.provider(), paid, tenant, receipt.id());
        require(mapper.confirmDeposits(tenant, receipt.order()) == count, "实收押金分项不符");
    }

    /** 变更补差或结算补缴迟到回调入账后，直接登记全额原路退款待复核，避免回调无限重试与资金悬空。 */
    private void requestLateAuxRefund(long tenant, Receipt receipt, int status, LocalDateTime paid, String trade, String reason) {
        long payment = receipt.id();
        require(mapper.markLateAuxPaid(tenant, payment, paid, trade) == 1, "迟到补款状态冲突");
        var key = new RentalPaymentMapper.GeneratedKey();
        require(mapper.requestLateAuxRefund(tenant, payment, reason, key) == 1 && key.getId() != null,
                "请核对迟到补款及退款记录");
        require(mapper.allocateLateRefund(tenant, payment, key.getId()) > 0, "缺少原收款分项");
        stateService.lateAuxPayment(tenant, receipt.order(), status);
    }

    /** 只对已查证的原交易分项预留全额退款，不提交渠道，仍需原有两级审批。 */
    private void requestLateRefund(long tenant, Receipt receipt, int status, LocalDateTime paid, String trade) {
        long payment = receipt.id();
        require(mapper.markLatePaid(tenant, payment, paid, trade) == 1, "迟到收款状态冲突");
        var key = new RentalPaymentMapper.GeneratedKey();
        require(mapper.requestLateRefund(tenant, payment, key) == 1, "请核对迟到支付的库存和退款");
        require(mapper.allocateLateRefund(tenant, payment, key.getId()) > 0, "缺少原收款分项");
        int deposits = mapper.recordDeposits(receipt.provider(), paid, tenant, payment);
        require(mapper.reserveLateDeposits(tenant, payment) == deposits
                && mapper.insertLateActions(tenant, payment, key.getId()) == deposits, "迟到支付押金不符");
        stateService.latePayment(tenant, receipt.order(), status);
    }
}
