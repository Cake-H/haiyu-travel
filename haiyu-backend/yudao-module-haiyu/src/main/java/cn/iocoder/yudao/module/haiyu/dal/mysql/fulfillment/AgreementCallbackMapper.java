package cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment;

import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractSigningApi.Agreement;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AgreementCallbackMapper {

    Agreement lockAgreement(@Param("tenant") long tenant, @Param("id") long id, @Param("number") String number,
                            @Param("account") long account, @Param("ref") String reference, @Param("amount") long amount,
                            @Param("cancel") boolean cancel);

    int voidContract(@Param("tenant") long tenant, @Param("agreement") Agreement agreement);

}
