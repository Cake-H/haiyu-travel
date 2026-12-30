package cn.iocoder.yudao.module.haiyu.dal.mysql.rental;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.rental.RentalReservationDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RentalReservationMapper extends BaseMapperX<RentalReservationDO> {

    record OptionRow(Long id, String name, Long price, Integer feeType, String description) {
    }

    record SelectionRow(String options, byte[] contact, Long employee) {
    }

    record QuoteRow(Long customer, Long store, String snapshot, Boolean valid, Long fee, byte[] address) {
    }

    record CustomerOrder(Long id, Long store, Long customer) {
    }

    /** 查询门店可选服务及分单位价格。 */
    List<RentalReservationMapper.OptionRow> selectOptions(@Param("tenant") Long tenant, @Param("store") Long store);

    /** 绑定报价、开单员工和选项快照。 */
    int insertSelection(@Param("tenant") Long tenant, @Param("quote") Long quote, @Param("employee") Long employee,
            @Param("options") String options, @Param("contact") byte[] contact);

    /** 保存会员报价及配送费快照。 */
    int insertReservation(@Param("tenant") Long tenant, @Param("quote") Long quote, @Param("customer") Long customer,
            @Param("address") byte[] address, @Param("fee") Long fee);

    /** 锁定当前租户报价选项。 */
    List<RentalReservationMapper.SelectionRow> lockSelection(@Param("tenant") Long tenant,
            @Param("quote") Long quote);

    /** 按报价定位门店用于员工复验。 */
    Long selectStore(@Param("tenant") Long tenant, @Param("quote") Long quote);

    /** 锁定报价与预订信息，返回有效性及客户归属。 */
    List<RentalReservationMapper.QuoteRow> lockQuote(@Param("tenant") Long tenant, @Param("quote") Long quote,
            @Param("member") Long member);

    /** 锁定报价对应的转单占位，不向非原客户返回订单号。 */
    List<String> selectNumbers(@Param("store") Long store, @Param("tenant") Long tenant, @Param("quote") Long quote,
            @Param("customer") Long customer, @Param("assisted") boolean assisted);

    /** 记录会员同意的条款版本。 */
    int acceptTerms(@Param("terms") String terms, @Param("tenant") Long tenant, @Param("quote") Long quote);

    /** 转单时写入首个订单版本及凭据摘要。 */
    int insertRevision(@Param("employee") Long employee, @Param("contact") byte[] contact,
            @Param("digest") byte[] digest, @Param("address") byte[] address, @Param("terms") String terms,
            @Param("options") String options, @Param("tenant") Long tenant, @Param("number") String number);

    /** 按当前客户查询本人订单。 */
    List<RentalReservationMapper.CustomerOrder> selectOwned(@Param("tenant") Long tenant,
            @Param("member") Long member, @Param("number") String number);
}
