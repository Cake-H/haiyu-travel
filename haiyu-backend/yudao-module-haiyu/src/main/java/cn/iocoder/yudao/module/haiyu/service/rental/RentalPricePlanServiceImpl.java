package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.CalendarRow;
import cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.Rates;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalCatalogMapper;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

@Service
@RequiredArgsConstructor
public class RentalPricePlanServiceImpl implements RentalPricePlanService {

    private final RentalCatalog catalog;
    private final StoreService stores;
    private final RentalCatalogMapper mapper;

    /** 发布指定门店车型的计价规则。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publish(Rates r) {
        long tenant = catalog.activeStore(r.storeId()).getTenantId();
        long span = ChronoUnit.DAYS.between(r.start(), r.end());
        require(span >= 0 && span < 366 && r.start().getYear() >= 2000 && r.end().getYear() < 9999, "请配置 1 至 366 天的价格");
        require(r.freeDays() <= r.minDays(), "免租天数不能超过起享天数");
        List<Long> vehicles = mapper.lockVehicles(tenant, r.storeId(), r.modelId());
        require(!vehicles.isEmpty(), "本店未登记该车型");
        var planKey = new RentalCatalogMapper.GeneratedKey();
        mapper.insertPlan(tenant, r.storeId(), r.modelId(), UUID.randomUUID().toString().replace("-",""), r.daily(),
                r.service(), r.deposit(), r.violation(), r.minDays(), r.freeDays(), planKey);
        long plan = planKey.getId();
        List<LocalDate> dates = r.start().datesUntil(r.end().plusDays(1)).toList();
        mapper.publishPrices(tenant, r.storeId(), r.modelId(), plan, dates, r.daily());
        for (long vehicle : vehicles) {
            mapper.publishStock(tenant, r.storeId(), r.modelId(), vehicle, dates);
            mapper.applyActiveBlocks(tenant, r.storeId(), vehicle, r.start(), r.end());
        }
    }

    /** 返回指定起始日期之后的车型价格日历。 */
    @Override
    public List<CalendarRow> calendar(long storeId, long modelId, LocalDate start) {
        long tenant = stores.getStore(storeId).getTenantId();
        return mapper.selectCalendar(tenant, storeId, modelId, start, start.plusDays(30));
    }
}
