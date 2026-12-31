package cn.iocoder.yudao.module.haiyu.service.customer;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo.CustomerBlacklistCreateReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo.CustomerBlacklistLiftReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo.CustomerBlacklistRespVO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerBlacklistMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.UNAUTHORIZED;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 管理当前企业租户的客户黑名单限制及解除记录。 */
@Service
@RequiredArgsConstructor
public class CustomerBlacklistServiceImpl implements CustomerBlacklistService {

    private final CustomerBlacklistMapper blacklistMapper;

    /** 按租户、客户与状态分页查询客户黑名单记录。 */
    @Override
    public List<CustomerBlacklistRespVO> list(Long customerId, Boolean activeOnly, String reasonCode, long after) {
        Actor actor = requireAdminActor();
        String code = reasonCode == null || reasonCode.isBlank() ? null : reasonCode.trim();
        return blacklistMapper.selectList(actor.tenantId(), customerId, activeOnly, code, Math.max(0L, after))
                .stream()
                .map(row -> new CustomerBlacklistRespVO(row.id(), row.customerId(), row.customerNo(),
                        row.reasonCode(), row.sourceType(), row.sourceId(), row.effectiveAt(),
                        row.expireAt(), row.liftedAt(), row.staffId(), row.reason(),
                        Integer.valueOf(1).equals(row.active()), row.gmtCreate()))
                .toList();
    }

    /** 校验客户归属与时间区间后登记新的黑名单限制。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(CustomerBlacklistCreateReqVO req) {
        Actor actor = requireAdminActor();
        if (blacklistMapper.countCustomer(actor.tenantId(), req.customerId()) == 0) {
            throw invalidParamException("客户不存在或不属于当前企业");
        }
        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);
        if (req.expireAt() != null && !req.expireAt().isAfter(nowUtc)) {
            throw invalidParamException("黑名单到期时间必须晚于当前 UTC 时间");
        }
        String sourceType = req.sourceType() == null || req.sourceType().isBlank() ? "MANUAL" : req.sourceType().trim();
        blacklistMapper.insertBlacklist(actor.tenantId(), req.customerId(), req.reasonCode().trim(),
                sourceType, req.sourceId(), nowUtc, req.expireAt(), actor.userId(), req.reason().trim());
    }

    /** 解除当前租户下生效中的黑名单记录。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void lift(CustomerBlacklistLiftReqVO req) {
        Actor actor = requireAdminActor();
        if (blacklistMapper.liftBlacklist(actor.tenantId(), req.id(), actor.userId(), req.reason().trim()) != 1) {
            throw invalidParamException("黑名单记录不存在或已解除");
        }
    }

    /** 核对后台管理员身份与本租户边界，禁止平台代访直接修改企业风控黑名单。 */
    private Actor requireAdminActor() {
        LoginUser user = SecurityFrameworkUtils.getLoginUser();
        if (user == null || user.getId() == null) {
            throw exception(UNAUTHORIZED);
        }
        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null || TenantContextHolder.isIgnore() || user.getVisitTenantId() != null
                || !Objects.equals(tenantId, user.getTenantId())
                || !Objects.equals(user.getUserType(), UserTypeEnum.ADMIN.getValue())) {
            throw exception(FORBIDDEN);
        }
        return new Actor(tenantId, user.getId());
    }

    private record Actor(long tenantId, long userId) {
    }
}
