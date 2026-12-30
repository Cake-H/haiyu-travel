package cn.iocoder.yudao.module.haiyu.api.finance;

import cn.iocoder.yudao.module.haiyu.api.finance.dto.RefundIntentDTO;
import cn.iocoder.yudao.module.haiyu.api.finance.dto.RefundSettlementDTO;

import java.time.LocalDateTime;
import java.util.Optional;

public interface RefundIntentApi {

    /** 短事务内验证审批及可退额度并提交唯一意图，金额为分。 */
    RefundIntentDTO prepare(long storeId, long refundId, String reason);

    /** 核实原生退款证据后绑定，重复关联同一编号幂等。 */
    void associate(String number, long payRefundId);

    /** 核对成功证据并按分过账，重复通知不新增分录。 */
    Optional<RefundSettlementDTO> confirm(String number, long payRefundId, String paymentNumber,
                                          int amountCent, LocalDateTime refundedAt);

    /** 仅接受已核验的渠道失败终态，保留原单和审计。 */
    void fail(String number, long payRefundId, String paymentNumber, int amountCent);


    /** 财务核查处理中退款，返回是否已有可绑定的 Pay 凭据，绝不触发出款。 */
    boolean inspect(long storeId, long refundId, String reason);

}
