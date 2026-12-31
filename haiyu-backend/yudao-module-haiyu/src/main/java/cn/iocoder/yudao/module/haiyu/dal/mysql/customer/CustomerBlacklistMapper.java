package cn.iocoder.yudao.module.haiyu.dal.mysql.customer;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/** 客户风控黑名单数据访问。 */
@Mapper
public interface CustomerBlacklistMapper {

    List<BlacklistRow> selectList(@Param("tenant") long tenant,
                                  @Param("customerId") Long customerId,
                                  @Param("activeOnly") Boolean activeOnly,
                                  @Param("reasonCode") String reasonCode,
                                  @Param("after") long after);

    int countCustomer(@Param("tenant") long tenant, @Param("customerId") long customerId);

    int insertBlacklist(@Param("tenant") long tenant,
                        @Param("customerId") long customerId,
                        @Param("reasonCode") String reasonCode,
                        @Param("sourceType") String sourceType,
                        @Param("sourceId") Long sourceId,
                        @Param("effectiveAt") LocalDateTime effectiveAt,
                        @Param("expireAt") LocalDateTime expireAt,
                        @Param("staffId") long staffId,
                        @Param("reason") String reason);

    int liftBlacklist(@Param("tenant") long tenant,
                      @Param("id") long id,
                      @Param("staffId") long staffId,
                      @Param("reason") String reason);

    record BlacklistRow(Long id, Long customerId, String customerNo, String reasonCode,
                        String sourceType, Long sourceId, LocalDateTime effectiveAt,
                        LocalDateTime expireAt, LocalDateTime liftedAt, Long staffId,
                        String reason, Integer active, LocalDateTime gmtCreate) {
    }
}
