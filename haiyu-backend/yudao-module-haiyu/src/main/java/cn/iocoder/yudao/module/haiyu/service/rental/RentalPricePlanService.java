package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.CalendarRow;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.Rates;

import java.time.LocalDate;
import java.util.List;

/** 管理门店车型价目计划与已发布日历。 */
public interface RentalPricePlanService {

    /** 发布日价、基础服务费、押金和免租规则，不覆盖已有占用。 */
    void publish(Rates rates);

    /** 查询授权门店指定起始日的价格日历。 */
    List<CalendarRow> calendar(long storeId, long modelId, LocalDate start);
}
