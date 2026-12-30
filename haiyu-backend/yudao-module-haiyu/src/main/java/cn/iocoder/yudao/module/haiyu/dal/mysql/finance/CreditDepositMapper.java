package cn.iocoder.yudao.module.haiyu.dal.mysql.finance;

import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CreditDepositMapper {

    int apply(@Param("tenant") long tenant, @Param("customer") long customer, @Param("order") long order,
              @Param("request") String request);

    int reject(@Param("tenant") long tenant, @Param("request") String request, @Param("customer") long customer,
               @Param("order") long order);

    int evaluate(@Param("tenant") long tenant, @Param("request") String request, @Param("customer") long customer,
                 @Param("order") long order, @Param("account") long account, @Param("reference") String reference,
                 @Param("score") int score, @Param("limit") long limit, @Param("status") int status,
                 @Param("threshold") int threshold, @Param("until") LocalDateTime until);

    List<Long> lockDeposit(@Param("tenant") long tenant, @Param("request") String request,
                           @Param("provider") long provider, @Param("customer") long customer,
                           @Param("order") long order, @Param("amount") long amount);

    int countConfirmed(@Param("tenant") long tenant, @Param("provider") long provider,
                       @Param("reference") String reference, @Param("amount") long amount,
                       @Param("order") long order);

    int freeze(@Param("tenant") long tenant, @Param("deposit") long deposit, @Param("request") String request);

    int recordFreeze(@Param("tenant") long tenant, @Param("deposit") long deposit, @Param("provider") long provider,
                     @Param("reference") String reference, @Param("amount") long amount);

    int release(@Param("tenant") long tenant, @Param("action") String action, @Param("provider") long provider,
                @Param("reference") String reference, @Param("amount") long amount);

}
