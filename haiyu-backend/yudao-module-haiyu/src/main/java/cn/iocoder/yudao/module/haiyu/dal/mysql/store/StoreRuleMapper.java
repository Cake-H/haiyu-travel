package cn.iocoder.yudao.module.haiyu.dal.mysql.store;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 门店营业时段与配送规则数据访问。 */
@Mapper
public interface StoreRuleMapper {

    List<ServiceHourRow> selectServiceHours(@Param("tenant") long tenant, @Param("storeId") long storeId);

    int softDeleteServiceHours(@Param("tenant") long tenant, @Param("storeId") long storeId);

    int upsertServiceHour(@Param("tenant") long tenant, @Param("storeId") long storeId,
                          @Param("serviceType") int serviceType, @Param("weekdayNo") int weekdayNo,
                          @Param("startMinute") int startMinute, @Param("endMinute") int endMinute);

    List<DeliveryRuleRow> selectDeliveryRules(@Param("tenant") long tenant, @Param("storeId") long storeId);

    int insertDeliveryRule(@Param("tenant") long tenant, @Param("storeId") long storeId,
                           @Param("ruleCode") String ruleCode, @Param("serviceType") int serviceType,
                           @Param("minDistanceMeter") int minDistanceMeter,
                           @Param("maxDistanceMeter") Integer maxDistanceMeter,
                           @Param("feeCent") long feeCent,
                           @Param("freeOrderAmountCent") Long freeOrderAmountCent,
                           @Param("priority") int priority, @Param("enabled") int enabled);

    int updateDeliveryRule(@Param("tenant") long tenant, @Param("storeId") long storeId,
                           @Param("id") long id, @Param("serviceType") int serviceType,
                           @Param("minDistanceMeter") int minDistanceMeter,
                           @Param("maxDistanceMeter") Integer maxDistanceMeter,
                           @Param("feeCent") long feeCent,
                           @Param("freeOrderAmountCent") Long freeOrderAmountCent,
                           @Param("priority") int priority, @Param("enabled") int enabled);

    int softDeleteDeliveryRule(@Param("tenant") long tenant, @Param("storeId") long storeId, @Param("id") long id);

    record ServiceHourRow(Long id, Integer serviceType, Integer weekdayNo, Integer startMinute, Integer endMinute) {
    }

    record DeliveryRuleRow(Long id, String ruleCode, Integer serviceType, Integer minDistanceMeter,
                           Integer maxDistanceMeter, Long feeCent, Long freeOrderAmountCent,
                           Integer priority, Integer enabled) {
    }
}
