package cn.iocoder.yudao.module.haiyu.dal.mysql.finance;

import cn.iocoder.yudao.module.haiyu.api.finance.dto.RecoveryTaskDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PaymentRecoveryMapper {

    /** 选取到期在途支付。 */
    List<RecoveryTaskDTO> selectPayments(@Param("tenant") long tenant);

    /** 仅选取已有 Pay 终态的退款，禁止补发。 */
    List<RecoveryTaskDTO> selectRefunds(@Param("tenant") long tenant);


    /** 仅用于告警，超过观察期仍无关联时交由财务核实。 */
    Long oldestUnbound(@Param("tenant") long tenant, @Param("minutes") int minutes);

}
