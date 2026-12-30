package cn.iocoder.yudao.module.haiyu.service.integration;

import cn.iocoder.yudao.module.haiyu.framework.security.MiniMemberContext;
import cn.iocoder.yudao.module.haiyu.api.customer.StoreStaffApi;
import cn.iocoder.yudao.module.haiyu.api.integration.ChannelResourceApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ChannelResourceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 将门店车辆及商品映射到渠道资源。 */
@Service
@RequiredArgsConstructor
public class ChannelResourceServiceImpl implements ChannelResourceApi {

    private final ChannelResourceMapper mapper;
    private final StoreStaffApi staff;

    /** 查询外部车辆信息前校验门店、车辆和服务账号的关联。 */
    @Override
    public String vehicle(long store, long vehicle, long account, boolean gps) {
        long tenant = fleetTenant(store);
        if (gps) {
            List<String> serials = mapper.serials(tenant, store, vehicle, account);
            if (serials.size() != 1 || serials.get(0).isBlank()) {
                throw invalidParamException("请检查本店车辆设备绑定");
            }
            return serials.get(0);
        }
        String plate = mapper.plate(tenant, store, vehicle);
        if (plate == null || plate.isBlank()) {
            throw invalidParamException("车辆不属于本店");
        }
        return plate;
    }

    /** 更新与当前账号匹配的车辆设备心跳。 */
    @Override
    public void heartbeat(long store, long vehicle, long account, String serial, boolean online) {
        if (mapper.heartbeat(fleetTenant(store), store, vehicle, account, serial, online) != 1) {
            throw invalidParamException("车辆或设备绑定已变更");
        }
    }

    /** 按商品种类和门店解析外部服务编码。 */
    @Override
    public String product(long store, long item, boolean model) {
        String code = model ? mapper.model(tenant(), store, item) : mapper.extra(tenant(), store, item);
        if (code == null) {
            throw invalidParamException("商品不可用");
        }
        return code;
    }

    /** 核对门店车队作业权限并返回租户。 */
    private long fleetTenant(long store) {
        long tenant = tenant();
        var operator = staff.current().orElseThrow(() -> exception(FORBIDDEN));
        if (!operator.fleet() || operator.branches().stream().noneMatch(branch -> branch.id() == store)) {
            throw exception(FORBIDDEN);
        }
        return tenant;
    }

    /** 限定渠道资源查询所属的企业。 */
    private long tenant() {
        return MiniMemberContext.require().getTenantId();
    }

}
