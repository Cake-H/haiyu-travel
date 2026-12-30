package cn.iocoder.yudao.module.haiyu.dal.mysql.rental;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.operations.StoreStockDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Mapper
public interface RentalOfferMapper extends BaseMapperX<StoreStockDO> {

    record StoreRow(Long id, String name, String city, String address, String phone, String guide, BigDecimal lat,
            BigDecimal lng, Boolean delivery, String zone, String hours) {
    }

    record Car(Long id, String name, String brand, Integer seats, Integer gearbox, Integer energy, String license,
            String picture, String gallery, Long daily, Long deposit, Boolean available, String groupName) {
    }

    List<RentalOfferMapper.StoreRow> selectStores(@Param("tenant") Long tenant);

    List<Integer> selectHours(@Param("weekday") Integer weekday, @Param("minute") Integer minute,
            @Param("tenant") Long tenant, @Param("store") Long store, @Param("type") Integer type);

    List<RentalOfferMapper.Car> selectCars(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("start") LocalDate start, @Param("end") LocalDate end, @Param("dates") Integer dates,
            @Param("last") LocalDate last, @Param("days") Integer days);
}
