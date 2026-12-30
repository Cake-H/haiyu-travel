package cn.iocoder.yudao.module.haiyu.dal.mysql.customer;

import java.time.LocalDate;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerIdentityApi.Phone;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerIdentityApi.Proof;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CustomerIdentityMapper {

    List<Long> lockOwner(@Param("tenant") long tenant, @Param("member") long member);

    int reserve(@Param("tenant") long tenant, @Param("customer") long customer, @Param("phone") Phone phone,
                @Param("status") int status);

    Long lockPhone(@Param("tenant") long tenant, @Param("digest") byte[] digest);

    int change(@Param("tenant") long tenant, @Param("customer") long customer, @Param("digest") byte[] digest,
               @Param("status") int status);

    int expireIdentities(@Param("tenant") long tenant, @Param("customer") long customer);

    int expireLicences(@Param("tenant") long tenant, @Param("customer") long customer);

    int insertIdentity(@Param("tenant") long tenant, @Param("customer") long customer, @Param("proof") Proof proof);

    int insertLicence(@Param("tenant") long tenant, @Param("customer") long customer, @Param("proof") Proof proof);

    /** 锁定当前生效且未解除的限制。 */
    List<Long> lockRestrictions(
            @Param("tenant") long tenant,
            @Param("customer") long customer);

    /** 校验证件有效期覆盖整个租期并匹配车型。 */
    List<Long> lockLicenses(
            @Param("model") long model,
            @Param("tenant") long tenant,
            @Param("customer") long customer,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);
}
