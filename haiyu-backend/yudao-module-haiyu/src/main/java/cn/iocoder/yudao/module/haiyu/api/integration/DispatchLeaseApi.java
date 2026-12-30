package cn.iocoder.yudao.module.haiyu.api.integration;

import cn.iocoder.yudao.module.haiyu.api.finance.dto.RecoveryTaskDTO;

/** 短事务领取。到期后可以被其他实例接管，只有本次领取能标记完成。 */
public interface DispatchLeaseApi {

    int claimRecovery(RecoveryTaskDTO task);

    void finishRecovery(RecoveryTaskDTO task, int attempt);

    int claimBackup(long account, long file);

    void finishBackup(long account, long file, int attempt);

}
