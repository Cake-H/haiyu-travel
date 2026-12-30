package cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.fulfillment.RentalHandoverDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface RentalHandoverMapper extends BaseMapperX<RentalHandoverDO> {

    @lombok.Getter
    @lombok.Setter
    class GeneratedKey {
        private Long id;
    }

    record Task(Long id, Long orderId, Long customer, Long store, Integer type, Long vehicle, int revision) {
    }

    List<RentalHandoverMapper.Task> lockOwnedTask(@Param("tenant") Long tenant, @Param("member") Long member,
            @Param("number") String number);

    int invalidate(@Param("tenant") Long tenant, @Param("orderId") Long orderId, @Param("type") Integer type);

    int insertCode(@Param("tenant") Long tenant, @Param("orderId") Long orderId, @Param("task") Long task,
            @Param("customer") Long customer, @Param("store") Long store, @Param("type") Integer type,
            @Param("token") String token);

    List<RentalHandoverMapper.Task> lockCode(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("task") Long task, @Param("staff") Long staff, @Param("token") String token);

    List<Long> selectChanges(@Param("tenant") Long tenant, @Param("orderId") Long orderId);

    Integer lockEnergy(@Param("tenant") Long tenant, @Param("store") Long store, @Param("vehicle") Long vehicle);

    int insertHandover(@Param("revision") int revision, @Param("tenant") Long tenant, @Param("number") String number, @Param("orderId") Long orderId,
            @Param("task") Long task, @Param("vehicle") Long vehicle, @Param("store") Long store,
            @Param("staff") Long staff, @Param("type") Integer type, @Param("mileage") BigDecimal mileage,
            @Param("fuel") Integer fuel, @Param("charge") Integer charge, @Param("frontLeft") Long frontLeft,
            @Param("frontRight") Long frontRight, @Param("rearLeft") Long rearLeft,
            @Param("rearRight") Long rearRight, @Param("dashboard") Long dashboard,
            @Param("confirmation") Long confirmation, @Param("checklist") String checklist,
            @Param("key") GeneratedKey key);

    int consume(@Param("handover") Long handover, @Param("tenant") Long tenant, @Param("token") String token);

    int completeTask(@Param("tenant") Long tenant, @Param("task") Long task);

    int insertTaskLog(@Param("tenant") Long tenant, @Param("task") Long task, @Param("staff") Long staff,
            @Param("reason") String reason);

    Task lockCorrection(@Param("tenant") long tenant, @Param("member") long member,
                        @Param("number") String number, @Param("task") long task);

    int countMatchingReadings(@Param("tenant") long tenant, @Param("task") long task,
                              @Param("revision") int revision, @Param("mileage") BigDecimal mileage,
                              @Param("energy") int energy);

    int approveHandover(@Param("staff") Long staff, @Param("reason") String reason, @Param("tenant") Long tenant,
            @Param("store") Long store, @Param("handover") Long handover);

    int returnHandover(@Param("tenant") long tenant, @Param("store") long store, @Param("id") long id,
                       @Param("staff") long staff, @Param("reason") String reason);
}
