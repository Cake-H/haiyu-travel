package cn.iocoder.yudao.module.haiyu.dal.mysql.integration;

import cn.iocoder.yudao.module.haiyu.api.integration.ChannelCallbackApi.Ticket;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.ChannelReceiptDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ChannelReceiptMapper extends BaseMapperX<ChannelReceiptDO> {

    record Delivery(String type, String state) {
    }

    Long selectPendingOrder(@Param("tenant") Long tenant, @Param("member") Long member, @Param("number") String number);

    List<Delivery> selectDelivery(@Param("tenant") Long tenant, @Param("member") Long member,
                                  @Param("number") String number);

    int allowRetry(@Param("tenant") Long tenant, @Param("id") long id);

    int recordRetry(@Param("tenant") Long tenant, @Param("id") long id,
                    @Param("staff") Long staff, @Param("reason") String reason);

    Ticket lockTicket(@Param("tenant") long tenant, @Param("key") String key);

    int complete(@Param("tenant") long tenant, @Param("key") String key,
                 @Param("state") String state, @Param("digest") byte[] digest);

}
