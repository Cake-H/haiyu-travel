package cn.iocoder.yudao.module.haiyu.service.tenant;

import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.haiyu.dal.mysql.platform.BusinessDefaultsMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.platform.PlatformOverviewMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 在指定租户上下文内按唯一键补充配置，不覆盖既有值。 */
@Service
@RequiredArgsConstructor
public class BusinessDefaultsService {

    private final BusinessDefaultsMapper defaults;
    private final PlatformOverviewMapper platform;

    /** 仅补齐目标企业缺少的默认项，支持重复执行。 */
    @Transactional(rollbackFor = Exception.class)
    public boolean initialize(long tenantId) {
        if (platform.lockTenant(tenantId) == null) {
            return false;
        }
        TenantUtils.execute(tenantId, () -> {
            defaults.insertConfig(tenantId);
            defaults.insertDictionary(tenantId);
        });
        return true;
    }
}
