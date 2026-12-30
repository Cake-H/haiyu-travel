package cn.iocoder.yudao.module.haiyu.dal.mysql.finance;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.finance.RentalPaymentDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RentalPaymentMapper extends BaseMapperX<RentalPaymentDO> {

    @lombok.Data
    class GeneratedKey {
        private Long id;
    }

    record Bill(long id, long store, long rent, long deposit, LocalDateTime deadline, Long supplementId) {
    }

    record Receipt(long id, long order, long amount, int status, long provider, Long revision, Long change, String trade) {
    }

    record ExpiredPending(long id, Long payOrderId) {
    }

    /** 锁定本人未过期的人民币首付款订单。 */
    List<Bill> lockRent(
            @Param("tenant") long tenant,
            @Param("number") String number,
            @Param("member") long member);

    /** 锁定已确认结算版本的人民币补缴。 */
    List<Bill> lockSupplement(
            @Param("tenant") long tenant,
            @Param("number") String number,
            @Param("member") long member);

    /** 锁定已复核且版本仍有效的变更补差。 */
    List<Bill> lockDifference(
            @Param("tenant") long tenant,
            @Param("number") String number,
            @Param("member") long member,
            @Param("revision") int revision,
            @Param("changeNo") String changeNo);

    /** 按应用和商户标识查询已授权支付账号。 */
    List<Long> selectAccounts(
            @Param("tenant") long tenant,
            @Param("app") String app,
            @Param("merchant") String merchant);

    /** 仅复用同店、同用途、人民币金额及分项一致的在途收款。 */
    List<Long> selectPending(
            @Param("store") long store,
            @Param("amount") int amount,
            @Param("tenant") long tenant,
            @Param("orderId") long orderId,
            @Param("provider") long provider,
            @Param("revision") Long revision,
            @Param("change") Long change, @Param("member") long member, @Param("now") java.time.LocalDateTime now);

    /** 统计同一用途在途或已支付的全部记录，异常币种也占位。 */
    int countActive(
            @Param("tenant") long tenant,
            @Param("orderId") long orderId,
            @Param("revision") Long revision,
            @Param("change") Long change);

    /** 查找同一用途已过期但尚未关闭的本地待收款记录，用于先查单关单后再允许重试发起支付。 */
    List<ExpiredPending> selectExpiredPending(
            @Param("tenant") long tenant,
            @Param("orderId") long orderId,
            @Param("revision") Long revision,
            @Param("change") Long change);

    /** 登记人民币收款并回填主键，金额单位分。 */
    int insertPayment(
            @Param("key") GeneratedKey key,
            @Param("tenant") long tenant,
            @Param("number") String number,
            @Param("orderId") long orderId,
            @Param("store") long store,
            @Param("provider") long provider,
            @Param("amount") long amount,
            @Param("deadline") LocalDateTime deadline,
            @Param("payId") long payId,
            @Param("revision") Long revision,
            @Param("change") Long change);

    /** 汇总原单增值服务金额，单位分。 */
    long selectExtras(@Param("tenant") long tenant, @Param("orderId") long orderId);

    /** 追加增值服务收款分项。 */
    int insertExtraItem(
            @Param("tenant") long tenant,
            @Param("paymentId") long paymentId,
            @Param("amount") long amount);

    /** 追加租金收款分项。 */
    int insertRentItem(
            @Param("tenant") long tenant,
            @Param("paymentId") long paymentId,
            @Param("amount") long amount);

    /** 按押金科目追加收款分项。 */
    int insertDepositItems(
            @Param("paymentId") long paymentId,
            @Param("tenant") long tenant,
            @Param("orderId") long orderId,
            @Param("supplement") Long supplement);

    /** 核对未删除分项总额，单位分。 */
    long sumItems(@Param("tenant") long tenant, @Param("paymentId") long paymentId);

    /** 按租户和商户单号锁定回执对应的收款。 */
    List<Receipt> lockReceipt(
            @Param("tenant") long tenant,
            @Param("payId") long payId,
            @Param("number") String number);

    /** 仅关闭仍在途的收款。 */
    int closePayment(@Param("tenant") long tenant, @Param("paymentId") long paymentId);

    /** 按分项追加渠道成功时间对应的经营流水。 */
    int insertLedger(
            @Param("paid") LocalDateTime paid,
            @Param("tenant") long tenant,
            @Param("paymentId") long paymentId);

    /** 核验变更并登记补差支付。 */
    int payChange(
            @Param("paid") LocalDateTime paid,
            @Param("tradeNo") String tradeNo,
            @Param("tenant") long tenant,
            @Param("paymentId") long paymentId);

    /** 条件更新在途收款为成功。 */
    int markPaid(
            @Param("paid") LocalDateTime paid,
            @Param("tradeNo") String tradeNo,
            @Param("tenant") long tenant,
            @Param("paymentId") long paymentId);

    /** 记录押金收取动作。 */
    int recordDeposits(
            @Param("provider") long provider,
            @Param("paid") LocalDateTime paid,
            @Param("tenant") long tenant,
            @Param("paymentId") long paymentId);

    /** 按原订单确认押金状态。 */
    int confirmDeposits(@Param("tenant") long tenant, @Param("orderId") long orderId);

    /** 按支付编号及商户单号定位订单。 */
    Long selectOrderId(@Param("tenant") long tenant, @Param("payId") long payId, @Param("number") String number);

    /** 登记已释放库存对应的迟到收款。 */
    int markLatePaid(@Param("tenant") long tenant, @Param("payment") long payment, @Param("paid") LocalDateTime paid,
                     @Param("trade") String trade);

    /** 登记变更补差或结算补缴的迟到收款（兼容已关闭 status=5 的本地收款记录）。 */
    int markLateAuxPaid(@Param("tenant") long tenant, @Param("payment") long payment, @Param("paid") LocalDateTime paid,
                        @Param("trade") String trade);

    /** 为变更补差或结算补缴的迟到支付登记原路退款申请，禁止重复创建。 */
    int requestLateAuxRefund(@Param("tenant") long tenant, @Param("payment") long payment,
                             @Param("reason") String reason, @Param("key") GeneratedKey key);

    /** 检查结算补缴版本是否仍处于待补差状态。 */
    boolean isPayableSupplement(@Param("tenant") long tenant, @Param("orderId") long orderId,
                                @Param("revision") long revision);

    /** 为迟到支付登记原路退款申请，禁止重复创建。 */
    int requestLateRefund(@Param("tenant") long tenant, @Param("payment") long payment,
                          @Param("key") GeneratedKey key);

    /** 按原支付分项分配迟到退款。 */
    int allocateLateRefund(@Param("tenant") long tenant, @Param("payment") long payment, @Param("refund") long refund);

    /** 占用待退押金额度。 */
    int reserveLateDeposits(@Param("tenant") long tenant, @Param("payment") long payment);

    /** 登记押金待退动作。 */
    int insertLateActions(@Param("tenant") long tenant, @Param("payment") long payment, @Param("refund") long refund);

    /** 按租户、原支付应用、渠道与业务账号复核 Pay 最终证据，停发不妨碍历史入账。 */
    boolean matchesPayment(@Param("tenant") long tenant, @Param("payment") long payment,
                           @Param("trade") String trade, @Param("closed") boolean closed);


    /** 在订单锁内按原费用版本与实收押金逐项核对，补差和补缴只允许单行租金。 */
    boolean validAllocation(@Param("tenant") long tenant, @Param("payId") long payId);

}
