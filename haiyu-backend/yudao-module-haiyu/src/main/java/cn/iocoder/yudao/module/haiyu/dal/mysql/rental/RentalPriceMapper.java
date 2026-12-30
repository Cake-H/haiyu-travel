package cn.iocoder.yudao.module.haiyu.dal.mysql.rental;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.CancellationRule;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.rental.RentalPriceDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RentalPriceMapper extends BaseMapperX<RentalPriceDO> {

    @lombok.Getter
    @lombok.Setter
    class GeneratedKey {
        private Long id;
    }

    record Car(Long modelId, Long spuId, Long categoryId) {
    }

    record Rate(Long price, Long service, Long deposit, Long violation, Integer minDays, Integer freeDays,
                LocalDate date, long planId, int revision, String holidayFactor) {
    }

    List<RentalPriceMapper.Car> selectCar(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("vehicle") Long vehicle, @Param("ownOrder") Long ownOrder, @Param("reserve") boolean reserve);

    int insertQuote(@Param("tenant") Long tenant, @Param("number") String number, @Param("snapshot") String snapshot,
            @Param("store") Long store, @Param("model") Long model, @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end, @Param("payable") Long payable, @Param("deposit") Long deposit,
            @Param("customer") Long customer, @Param("key") GeneratedKey key);

    List<RentalPriceMapper.Rate> selectRates(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("model") Long model, @Param("start") LocalDate start, @Param("end") LocalDate end);

    CancellationRule selectCancellation(@Param("tenant") long tenant, @Param("store") long store);
}
