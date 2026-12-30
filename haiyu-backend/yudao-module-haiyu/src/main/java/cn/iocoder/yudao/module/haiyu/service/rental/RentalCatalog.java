package cn.iocoder.yudao.module.haiyu.service.rental;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.rental.RentalCatalogMapper;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import cn.iocoder.yudao.module.trade.dal.dataobject.order.TradeOrderDO;
import cn.iocoder.yudao.module.trade.dal.dataobject.order.TradeOrderItemDO;
import cn.iocoder.yudao.module.trade.service.order.handler.TradeOrderHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;
import static cn.iocoder.yudao.module.haiyu.api.rental.dto.RentalForms.*;

/** 管理车辆与原生商品、车型的绑定。 */
@Service
@RequiredArgsConstructor
public class RentalCatalog implements TradeOrderHandler {

    private final StoreService stores;
    private final RentalCatalogMapper mapper;

    /** 业务条件不满足时抛出统一参数异常。 */
    public static void require(boolean valid, String message) {
        if (!valid) {
            throw invalidParamException(message);
        }
    }

    /** 限定当前企业可营业门店。 */
    StoreDO activeStore(long id) {
        StoreDO store = stores.getStore(id);
        require(store.getStatus() == 1, "当前门店未营业");
        return store;
    }

    // 租车商品只走按档期锁车的预订流程。普通商品仍使用原生库存及履约。

    /** 创建订单前复核门店和车辆的可用条件。 */
    @Override
    public void beforeOrderCreate(TradeOrderDO order, List<TradeOrderItemDO> items) {
        for (TradeOrderItemDO item : items) {
            Integer count = mapper.countBySpu(TenantContextHolder.getRequiredTenantId(), item.getSpuId());
            require(count == 0, "租赁车型请先选择门店、车辆和租期");
        }
    }

    /** 按门店和关键词分页查询车辆。 */
    public List<VehicleRow> vehicles(long storeId, String keyword, int page) {
        StoreDO store = stores.getStore(storeId);
        return mapper.selectVehicles(store.getTenantId(), storeId, keyword, 50L*(page-1));
    }

    /** 登记车辆及关联车型，核验归属。 */
    @Transactional(rollbackFor = Exception.class)
    public void addVehicle(Vehicle form) {
        long tenant = activeStore(form.storeId()).getTenantId();
        var products = mapper.lockProduct(tenant, form.spuId());
        require(!products.isEmpty(), "请先在车型商品列表维护车型及品牌");
        var product = products.get(0);
        String name = product.name();
        require(name.length() <= 80 && product.brand().length() <= 80, "品牌及车型名称限 80 字");
        List<Long> ids = mapper.lockModels(tenant, form.spuId());
        long model;
        if (ids.isEmpty()) {
            var modelKey = new RentalCatalogMapper.GeneratedKey();
            mapper.insertModel(tenant, form.spuId(), "SPU-"+form.spuId(), product.brand(), name, form.seats(),
                form.gearbox(), form.energy(), form.licenseClass(), modelKey);
            model = modelKey.getId();
        } else {
            model = ids.get(0);
            Integer matches = mapper.countMatchingModel(tenant, model, form.seats(), form.gearbox(), form.energy(), form.licenseClass());
            require(matches == 1, "同一商品已绑定其他车型规格，请核对座位、能源、变速箱和准驾类别");
        }
        var vehicleKey = new RentalCatalogMapper.GeneratedKey();
        mapper.insertVehicle(tenant, form.storeId(), model, UUID.randomUUID().toString(),
                form.plateNo().trim().toUpperCase(java.util.Locale.ROOT), form.vin(), vehicleKey);
        long id = vehicleKey.getId();
        mapper.initializeStock(id, tenant, form.storeId(), model);
    }
}
