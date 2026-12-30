package cn.iocoder.yudao.module.haiyu.service.platform;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo.PlatformGrantReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo.PlatformGrantRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo.PlatformOverviewRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo.ProviderSummaryRespVO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.platform.PlatformOverviewMapper;
import cn.iocoder.yudao.module.haiyu.service.tenant.BusinessDefaultsService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.PLATFORM_TENANT_NOT_FOUND;

/** 平台侧企业概览与授权管理。 */
@Service
@RequiredArgsConstructor
public class PlatformOverviewServiceImpl implements PlatformOverviewService {

    private final PlatformOverviewMapper mapper;
    private final BusinessDefaultsService businessDefaults;

    @Value("${haiyu.platform.user-id}")
    private long owner;

    @Value("${haiyu.platform.tenant-id}")
    private long platformTenant;

    /** 仅允许平台所有者执行跨企业管理。 */
    private void requireOwner() {
        LoginUser user = SecurityFrameworkUtils.getLoginUser();
        if (TenantContextHolder.isIgnore()
                || owner <= 0 || platformTenant <= 0 || user == null || user.getVisitTenantId() != null
                || !UserTypeEnum.ADMIN.getValue().equals(user.getUserType())
                || !Objects.equals(user.getId(), owner) || !Objects.equals(user.getTenantId(), platformTenant)
                || !Objects.equals(TenantContextHolder.getTenantId(), platformTenant)) {
            throw exception(FORBIDDEN);
        }
    }

    /** 按平台权限聚合企业运行状况。 */
    @Override
    @Transactional(readOnly = true)
    public PlatformOverviewRespVO overview() {
        requireOwner();
        PlatformOverviewMapper.TenantCount count = mapper.selectTenantCount(platformTenant);
        // 唯一跨租户投影，仅返回渠道维度计数。先校验平台身份，再隔离忽略范围。
        List<ProviderSummaryRespVO> providers = TenantUtils.executeIgnore(mapper::selectProviderCounts).stream()
                .map(row -> new ProviderSummaryRespVO(row.service(), row.provider(), row.tenants(),
                        row.accounts(), row.enabled())).toList();
        return new PlatformOverviewRespVO(count.enterprises(), count.active(), count.expiring(), providers);
    }

    /** 进入目标企业上下文后执行初始化，避免把默认配置写到平台租户。 */
    @Override
    public void initializeBusiness(long tenantId) {
        requireOwner();
        if (!businessDefaults.initialize(tenantId)) {
            throw exception(PLATFORM_TENANT_NOT_FOUND);
        }
    }

    /** 读取目标企业的渠道授权。 */
    @Override
    public List<PlatformGrantRespVO> grants(long tenantId) {
        requireOwner();
        return TenantUtils.execute(tenantId, () -> mapper.selectGrants(tenantId)).stream()
                .map(row -> new PlatformGrantRespVO(row.provider(), row.enabled(), row.dailyLimit(), row.usedToday())).toList();
    }

    /** 写入企业授权变更并保留操作依据。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void grant(PlatformGrantReqVO request) {
        requireOwner();
        Long tenantId = request.tenantId();
        if (mapper.lockTenant(tenantId) == null) {
            throw exception(PLATFORM_TENANT_NOT_FOUND);
        }
        TenantUtils.execute(tenantId, () -> {
            mapper.upsertGrant(tenantId, request.provider().name(), request.enabled(), request.dailyLimit(), owner);
            if (!request.enabled()) {
                mapper.disableAccounts(tenantId, request.provider().name());
            }
        });
    }
}
