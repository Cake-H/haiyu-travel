package cn.iocoder.yudao.module.haiyu.dal.mysql.finance;

import cn.iocoder.yudao.module.haiyu.api.finance.RentalInvoiceApi.Bill;
import cn.iocoder.yudao.module.haiyu.api.finance.RentalInvoiceApi.Title;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface RentalInvoiceMapper {

    @lombok.Data
    class Generated {
        private Long id;
    }

    int processing(@Param("tenant") long tenant, @Param("id") long id, @Param("customer") long customer);

    int reject(@Param("tenant") long tenant, @Param("id") long id, @Param("customer") long customer);

    int archive(@Param("tenant") long tenant, @Param("id") long id, @Param("customer") long customer,
                @Param("provider") long provider, @Param("reference") String reference, @Param("file") long file,
                @Param("code") String code);

    List<Long> customers(@Param("tenant") long tenant, @Param("member") long member);

    int save(@Param("tenant") long tenant, @Param("customer") long customer, @Param("title") Title title,
             @Param("digest") byte[] digest, @Param("row") Generated row);

    List<Bill> bills(@Param("tenant") long tenant, @Param("order") long order, @Param("customer") long customer);

    Title title(@Param("tenant") long tenant, @Param("customer") long customer, @Param("id") long id);

    int submit(@Param("tenant") long tenant, @Param("order") long order, @Param("customer") long customer,
               @Param("number") String number, @Param("title") long title, @Param("original") Long original,
               @Param("snapshot") byte[] snapshot, @Param("row") Generated row);

    /** 只有匹配待处理渠道申请的发票可进入受理状态。 */
    int approveInvoice(
            @Param("tenant") long tenant,
            @Param("store") long store,
            @Param("invoice") long invoice);
}
