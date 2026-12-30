package cn.iocoder.yudao.module.haiyu.api.finance;

import cn.iocoder.yudao.module.haiyu.api.finance.dto.RecoveryTaskDTO;

import java.util.List;

public interface PaymentRecoveryApi {

    List<RecoveryTaskDTO> pending();

    int claim(RecoveryTaskDTO task);

    void complete(RecoveryTaskDTO task, int attempt);

}
