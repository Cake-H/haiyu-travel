package cn.iocoder.yudao.module.haiyu.dal.mysql.customer;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.customer.CustomerCareDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CustomerCareMapper extends BaseMapperX<CustomerCareDO> {

    @lombok.Getter
    @lombok.Setter
    class GeneratedKey {
        private Long id;
    }

    record Penalty(String number, String time, String deadline, String location, String note, Long fine,
            Long deduction, Integer status) {
    }

    record TicketRow(Long id, String number, String subject, String text, Integer type, Integer status, Boolean late,
            Long assignee, String orderNo) {
    }

    record Log(Integer actor, Integer action, String text, String time) {
    }

    List<Long> selectReview(@Param("tenant") Long tenant, @Param("orderId") Long orderId);

    int insertReview(@Param("service") Integer service, @Param("vehicle") Integer vehicle,
            @Param("store") Integer store, @Param("tags") String tags, @Param("content") String content,
            @Param("tenant") Long tenant, @Param("orderId") Long orderId, @Param("key") GeneratedKey key);

    int followUp(@Param("actor") Long actor, @Param("score") Integer score, @Param("nps") Integer nps,
            @Param("note") String note, @Param("tenant") Long tenant, @Param("orderId") Long orderId,
            @Param("store") Long store);

    int insertViolation(@Param("number") String number, @Param("time") LocalDateTime time,
            @Param("deadline") LocalDateTime deadline, @Param("location") String location,
            @Param("note") String note, @Param("photo") Long photo, @Param("fine") Long fine,
            @Param("tenant") Long tenant, @Param("orderId") Long orderId, @Param("key") GeneratedKey key);

    List<CustomerCareMapper.Penalty> selectViolations(@Param("tenant") Long tenant, @Param("orderId") Long orderId,
            @Param("customer") Long customer);

    int insertTicket(@Param("tenant") Long tenant, @Param("number") String number, @Param("customer") Long customer,
            @Param("store") Long store, @Param("orderId") Long orderId, @Param("type") Integer type,
            @Param("source") Integer source, @Param("subject") String subject, @Param("text") String text,
            @Param("minutes") Integer minutes, @Param("key") GeneratedKey key);

    List<CustomerCareMapper.TicketRow> selectTickets(@Param("tenant") Long tenant, @Param("ticket") Long ticket,
            @Param("store") Long store, @Param("member") Long member, @Param("dispatch") Boolean dispatch,
            @Param("staff") Long staff);

    List<CustomerCareMapper.Log> selectHistory(@Param("tenant") Long tenant, @Param("ticket") Long ticket);

    int updateTicket(@Param("status") Integer status, @Param("assignee") Long assignee, @Param("tenant") Long tenant,
                     @Param("ticket") Long ticket, @Param("expected") int expected);

    int insertLog(@Param("tenant") Long tenant, @Param("ticket") Long ticket, @Param("actor") Long actor,
            @Param("actorType") Integer actorType, @Param("action") Integer action, @Param("text") String text);

    int insertFollowUp(@Param("tenant") Long tenant, @Param("orderId") Long orderId);

    int recordDeduction(@Param("tenant") long tenant, @Param("order") long order,
                        @Param("violation") long violation, @Param("amount") long amount,
                        @Param("reverse") boolean reverse);

}
