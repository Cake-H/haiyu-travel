package cn.iocoder.yudao.module.haiyu.dal.mysql.rental;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.operations.StoreOrderDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RentalOrderQueryMapper extends BaseMapperX<StoreOrderDO> {

    record OrderRow(Long id, String number, String name, String store, String address, String phone, String guide,
            LocalDateTime start, LocalDateTime end, Long payable, Long deposit, Integer status, Boolean exception,
            Long seconds, Integer canCancel, Integer pickup, Long storeId, String zone) {
    }

    record LineRow(String label, String day, Integer direction, Long amount) {
    }

    record EventRow(Integer status, LocalDateTime time, String zone) {
    }

    record AddressRow(Long quote, byte[] address) {
    }

    record Driver(Long member, String plate) {
    }

    String selectZone(@Param("tenant") Long tenant, @Param("store") Long store);

    List<RentalOrderQueryMapper.OrderRow> selectOrders(@Param("tenant") Long tenant, @Param("number") String number,
            @Param("status") Integer status, @Param("customer") Long customer, @Param("plate") Boolean plate,
            @Param("filter") String filter, @Param("period") Integer period, @Param("until") LocalDateTime until,
            @Param("from") LocalDateTime from, @Param("store") Long store, @Param("member") Long member,
            @Param("employee") Long employee, @Param("offset") Long offset);

    List<RentalOrderQueryMapper.LineRow> selectLines(@Param("tenant") Long tenant, @Param("orderId") Long orderId);

    List<RentalOrderQueryMapper.EventRow> selectEvents(@Param("store") Long store, @Param("tenant") Long tenant,
            @Param("orderId") Long orderId);

    List<RentalOrderQueryMapper.AddressRow> selectAddress(@Param("tenant") Long tenant,
            @Param("orderId") Long orderId);

    List<RentalOrderQueryMapper.Driver> selectDriver(@Param("tenant") Long tenant, @Param("orderId") Long orderId,
            @Param("store") Long store);
}
