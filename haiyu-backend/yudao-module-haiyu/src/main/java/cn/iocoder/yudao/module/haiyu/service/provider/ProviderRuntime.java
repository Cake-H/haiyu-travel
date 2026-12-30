package cn.iocoder.yudao.module.haiyu.service.provider;

import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.integration.PaymentMerchantApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.MiniWechatBindingMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ProviderAccountMapper;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Provider;
import cn.iocoder.yudao.module.system.service.social.TenantMiniClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.INTEGRATION_WECHAT_BINDING_FAILED;

/** 在当前租户下解析服务路由与微信会员绑定。 */
@Service
@RequiredArgsConstructor
public class ProviderRuntime implements TenantMiniClient, PaymentMerchantApi {

    private final ProviderAccountMapper accounts;
    private final MiniWechatBindingMapper bindings;
    private final ProviderVault vault;

    public record Route(long tenant, long id, String type, Provider provider, String version, String external) {}
    public record Access(Route route, ProviderCredentials data) {

        /** 防止输出运行时访问对象时泄露凭据。 */
        @Override
        public String toString() {
            return "ProviderAccess[redacted]";
        }
    }

    /** 拒绝无租户及忽略隔离的运行上下文。 */
    public long tenant() {
        var user = SecurityFrameworkUtils.getLoginUser();
        Long tenant = TenantContextHolder.getTenantId();
        if (tenant == null || TenantContextHolder.isIgnore() || (user != null &&
                (!tenant.equals(user.getTenantId()) || user.getVisitTenantId() != null))) {
            throw exception(FORBIDDEN);
        }
        return tenant;
    }

    /** 查询可用路由，不向查询方返回密钥明文。 */
    public Optional<Route> find(String type) {
        long tenant = tenant();
        var rows = accounts.active(tenant, type).stream()
                .map(row -> new Route(tenant, row.getId(), type, Provider.valueOf(row.getProviderCode()),
                        row.getSecretRef(), row.getExternalAccountRef())).toList();
        if (rows.size() > 1) {
            throw invalidParamException("服务路由冲突，请联系管理员");
        }
        return rows.stream().findFirst();
    }

    /** 获取已启用的企业服务，未配置时拒绝调用。 */
    public Route require(String type) {
        return find(type).orElseThrow(() -> invalidParamException("企业尚未开通该服务"));
    }

    /** 获取实际业务调用所需的账号及凭据。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public Access use(String type) {
        return open(require(type), true);
    }

    /** 读取账号配置用于检查，不直接发起业务请求。 */
    public Access inspect(String type) {
        return open(require(type), false);
    }

    /** 仅校验已登记请求，禁止使用历史版本发起新业务。 */
    public ProviderCredentials receipt(long account, String type, String version) {
        if (version == null || !version.matches("local:v[1-9][0-9]{0,8}")
                || !accounts.knownReceipt(tenant(), account, type, version)) {
            throw exception(FORBIDDEN);
        }
        return vault.load(tenant(), account, version);
    }

    /** 解析原有版本供历史回执核验。 */
    ProviderCredentials previous(Route route, int version) {
        if (!"PAY".equals(route.type()) || !route.equals(require("PAY"))
                || !("local:v" + (version + 1)).equals(route.version())) throw exception(FORBIDDEN);
        return vault.load(route.tenant(), route.id(), "local:v" + version);
    }

    /** 按已授权的账号和版本加载凭据。 */
    Access open(Route route, boolean charge) {
        if (tenant() != route.tenant()) {
            throw exception(FORBIDDEN);
        }
        if (charge && accounts.reserve(route.tenant(), route.provider().name()) != 1) {
            throw invalidParamException("服务未授权或今日调用额度已用完");
        }
        if (!Objects.equals(route, require(route.type()))) {
            throw invalidParamException("账号版本已更新，请重试");
        }
        var data = vault.load(route.tenant(), route.id(), route.version());
        ProviderCatalog.validate(ProviderCatalog.get(route.type(), route.provider()), data);
        return new Access(route, data);
    }

    /** 判断当前企业是否启用微信小程序接入。 */
    @Override
    public boolean enabled() {
        return find("MINI").isPresent();
    }

    /** 按企业和微信身份查找已绑定会员。 */
    @Override
    public Long member(String openId) {
        return bindings.member(tenant(), require("MINI").id(), openId);
    }

    /** 按企业和会员查询微信身份。 */
    @Override
    public String openId(long member) {
        return bindings.openId(tenant(), require("MINI").id(), member);
    }

    /** 登记企业内的会员与微信身份关联。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bind(long member, String openId) {
        long tenant = tenant();
        long id = require("MINI").id();
        if (bindings.lockActiveMember(tenant, member) == null || openId == null || openId.isBlank()) {
            throw exception(FORBIDDEN);
        }
        Long owner = bindings.member(tenant, id, openId);
        if (owner != null && owner != member) {
            throw invalidParamException("该微信已绑定其他会员，请先办理换绑");
        }
        if (!openId.equals(bindings.openId(tenant, id, member))
                && bindings.replace(tenant, id, member, openId) != 1) {
            throw exception(INTEGRATION_WECHAT_BINDING_FAILED);
        }
    }

    /** 仅删除与当前会员匹配的绑定。 */
    @Override
    public void unbind(long member, String openId) {
        bindings.unbind(tenant(), require("MINI").id(), member, openId);
    }

    /** 读取当前小程序登录所需的企业凭据（直接复用 open 避免同类 @Transactional 自调用）。 */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public Credentials current() {
        var app = open(require("MINI"), true);
        var r = app.route();
        return new Credentials(app.data().apiKey(), app.data().apiSecret(), "haiyu:wx:" + r.tenant() + ":" + r.id()
                + ":" + r.version() + ":");
    }

    /** 校验会员租户与商户路由一致，不暴露凭据及内部账号对象。 */
    @Override
    public String requireMerchant(long tenant) {
        Route route = require("PAY");
        if (route.tenant() != tenant || route.external() == null || route.external().isBlank()) {
            throw exception(FORBIDDEN);
        }
        return route.external();
    }

}
