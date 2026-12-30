package cn.iocoder.yudao.module.haiyu.convert.rental;

import cn.iocoder.yudao.module.haiyu.api.rental.RentalOfferApi;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;

/** 仅供已通过营业校验的门店参与统一试算，租户取自登录上下文。 */
public final class RentalStoreConvert {

    private RentalStoreConvert() {
    }

    public static StoreDO toStore(RentalOfferApi.Store active, long tenant) {
        StoreDO store = new StoreDO();
        store.setTenantId(tenant);
        store.setId(active.id());
        store.setStatus(1);
        store.setTimeZone(active.zone());
        return store;
    }
}
