package cn.iocoder.yudao.module.haiyu.api.finance.dto;

/** 对账任务仅携带已有标识，不传递凭据。 */
public record RecoveryTaskDTO(Long tenantId, String key, String number, Long payId, boolean refund,
                              Long accountId) {
}
