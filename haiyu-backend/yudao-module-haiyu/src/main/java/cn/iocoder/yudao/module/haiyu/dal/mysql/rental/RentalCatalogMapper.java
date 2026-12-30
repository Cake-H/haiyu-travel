package cn.iocoder.yudao.module.haiyu.dal.mysql.rental;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.rental.RentalCatalogDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface RentalCatalogMapper extends BaseMapperX<RentalCatalogDO> {

    @lombok.Getter
    @lombok.Setter
    class GeneratedKey {
        private Long id;
    }

    record Product(String name, String brand) {
    }

    Integer countBySpu(@Param("tenant") Long tenant, @Param("spu") Long spu);

    List<RentalForms.VehicleRow> selectVehicles(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("keyword") String keyword, @Param("offset") Long offset);

    List<RentalCatalogMapper.Product> lockProduct(@Param("tenant") Long tenant, @Param("spu") Long spu);

    List<Long> lockModels(@Param("tenant") Long tenant, @Param("spu") Long spu);

    int insertModel(@Param("tenant") Long tenant, @Param("spu") Long spu, @Param("code") String code,
            @Param("brand") String brand, @Param("name") String name, @Param("seats") Integer seats,
            @Param("gearbox") Integer gearbox, @Param("energy") Integer energy, @Param("license") String license,
            @Param("key") GeneratedKey key);

    Integer countMatchingModel(@Param("tenant") Long tenant, @Param("model") Long model,
            @Param("seats") Integer seats, @Param("gearbox") Integer gearbox, @Param("energy") Integer energy,
            @Param("license") String license);

    int insertVehicle(@Param("tenant") Long tenant, @Param("store") Long store, @Param("model") Long model,
            @Param("code") String code, @Param("plate") String plate, @Param("vin") String vin,
            @Param("key") GeneratedKey key);

    int initializeStock(@Param("vehicle") Long vehicle, @Param("tenant") Long tenant, @Param("store") Long store,
            @Param("model") Long model);

    List<Long> lockVehicles(@Param("tenant") Long tenant, @Param("store") Long store, @Param("model") Long model);

    int insertPlan(@Param("tenant") Long tenant, @Param("store") Long store, @Param("model") Long model,
            @Param("code") String code, @Param("daily") Long daily, @Param("service") Long service,
            @Param("deposit") Long deposit, @Param("violation") Long violation, @Param("minDays") Integer minDays,
            @Param("freeDays") Integer freeDays, @Param("key") GeneratedKey key);

    int publishPrices(@Param("tenant") Long tenant, @Param("store") Long store, @Param("model") Long model,
            @Param("plan") Long plan, @Param("dates") List<LocalDate> dates, @Param("daily") Long daily);

    int publishStock(@Param("tenant") Long tenant, @Param("store") Long store, @Param("model") Long model,
            @Param("vehicle") Long vehicle, @Param("dates") List<LocalDate> dates);

    /** 将新铺设区间内落入有效停运/调拨占位期的可用库存同步置为 BLOCKED(4)。 */
    int applyActiveBlocks(@Param("tenant") Long tenant, @Param("store") Long store, @Param("vehicle") Long vehicle,
            @Param("start") LocalDate start, @Param("end") LocalDate end);

    List<RentalForms.CalendarRow> selectCalendar(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("model") Long model, @Param("start") LocalDate start, @Param("end") LocalDate end);
}
