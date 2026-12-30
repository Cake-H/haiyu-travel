package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.framework.ip.core.utils.AreaUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateFileApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOfferApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalOfferMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 游客可见的营业网点、已上架商品和全租期库存。 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RentalOfferServiceImpl implements RentalOfferApi {

    private final RentalOfferMapper mapper;
    private final PrivateFileApi attachments;
    @org.springframework.beans.factory.annotation.Value("${haiyu.mini.public-media-base:}")
    private String mediaBase;

    /** 查询可公开访问且尚未过期的在售车型媒体。 */
    @Override
    public List<Media> media(long storeId, long vehicleId) {
        long tenant = TenantContextHolder.getRequiredTenantId();
        active(storeId);
        if (mediaBase == null || !mediaBase.startsWith("https://") || !mediaBase.endsWith("/")) {
            return List.of();
        }
        return attachments.publicMedia(storeId, vehicleId)
                .stream().filter(m -> m.url().startsWith(tenant + "/") && !m.url().contains("..")
                        && m.url().matches("[a-zA-Z0-9/_.-]+"))
                .map(m -> new Media(m.type(), mediaBase + m.url(), m.hotspots())).toList();
    }

    /** 只返回当前企业对外营业的门店。 */
    @Override
    public List<Store> stores() {
        return mapper.selectStores(TenantContextHolder.getRequiredTenantId()).stream()
                .map(row -> {
            String code = row.city();
            var city = code.matches("[0-9]{6}") ? AreaUtils.getArea(Integer.valueOf(code)) : null;
            return new Store(row.id(), row.name(), city == null ? code : city.getName(),
                    row.address(), row.phone(), row.guide(), row.lat(),
                    row.lng(), row.delivery(), row.zone(), row.hours());
        }).toList();
    }

    /** 按企业核验所选门店能否办理预订。 */
    @Override
    public Store active(long id) {
        return stores().stream().filter(store -> store.id() == id).findFirst()
                .orElseThrow(() -> cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil
                        .invalidParamException("门店未营业"));
    }

    /** 核对租期先后次序与允许的预订时间。 */
    @Override
    public void validateTime(Store store, LocalDateTime start, LocalDateTime end, boolean delivery) {
        ZoneId zone = ZoneId.of(store.zone());
        require(start.isAfter(LocalDateTime.now(zone)) && end.isAfter(start) && end.getYear() < 9999
                && !end.isAfter(start.plusDays(366)), "请选择未来 1 至 366 个计费日内的取还时间");
        RentalPricing.utc(start, zone);
        RentalPricing.utc(end, zone);
        checkHours(store.id(), start, delivery ? 4 : 2);
        checkHours(store.id(), end, 3);
    }

    /** 按门店当地营业时间校验取还车时刻。 */
    @Override
    public void checkHours(long store, LocalDateTime at, int type) {
        int minute = at.getHour() * 60 + at.getMinute();
        var hours = mapper.selectHours(at.getDayOfWeek().getValue(), minute, TenantContextHolder.getRequiredTenantId(), store, type);
        require(!hours.contains(0), "所选取还时间不在门店服务时段内");
    }

    /** 按整个租期检查可用库存，正式提交时还需再次校验。 */
    @Override
    public List<Car> cars(long storeId, LocalDateTime start, LocalDateTime end) {
        return cars(storeId, start, end, false);
    }

    /** 筛选全租期可用车辆并应用取车方式要求。 */
    @Override
    public List<Car> cars(long storeId, LocalDateTime start, LocalDateTime end, boolean delivery) {
        Store store = active(storeId);
        require(!delivery || store.delivery(), "该门店暂不支持送车");
        validateTime(store, start, end, delivery);
        long tenant = TenantContextHolder.getRequiredTenantId();
        var dates = RentalPricing.occupied(start, end);
        int days = RentalPricing.billedDays(start, end);
        // 按车聚合库存，再按车型选一辆可用车。日均展示价为优惠前租金，最终价格由 RentalPricing 核定。
        return mapper.selectCars(tenant, storeId, dates.get(0), dates.get(dates.size() - 1), dates.size(), dates.get(days - 1),
                days).stream()
                .map(row -> new Car(row.id(), row.name(), row.brand(), row.seats(),
                row.gearbox(), row.energy(), row.license(), row.picture(), row.gallery(),
                row.daily(), row.deposit(), row.available(), row.groupName())).toList();
    }
}
