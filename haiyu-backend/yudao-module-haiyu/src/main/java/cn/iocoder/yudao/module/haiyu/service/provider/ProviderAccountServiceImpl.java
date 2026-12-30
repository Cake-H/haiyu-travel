package cn.iocoder.yudao.module.haiyu.service.provider;

import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ProviderAccountMapper;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.ProviderAccountDO;
import cn.iocoder.yudao.module.pay.api.channel.TenantPayChannelApi;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 企业服务账号管理，查询与密钥操作分开处理。 */
@Service
@RequiredArgsConstructor
public class ProviderAccountServiceImpl implements ProviderAccountService {

    private final ProviderAccountMapper accounts;
    private final TenantPayChannelApi channels;
    private final ProviderConnectionCheck connectionCheck;
    private final ProviderVault vault;
    @Autowired(required = false)
    private PermissionApi permissionApi;
    @Value("${haiyu.provider.notify-base:}")
    private String notifyBase;

    private record Binding(ProviderCatalog.Entry entry, String reference, String external, boolean enabled) {}

    /** 获取当前企业编号并检查全量数据访问范围，禁止限门店员工越权管理企业级三方密钥。 */
    private long tenant() {
        var user = SecurityFrameworkUtils.getLoginUser();
        Long tenantId = TenantContextHolder.getTenantId();
        if (user == null || tenantId == null || TenantContextHolder.isIgnore() || user.getVisitTenantId() != null
                || !UserTypeEnum.ADMIN.getValue().equals(user.getUserType()) || !tenantId.equals(user.getTenantId())) {
            throw exception(FORBIDDEN);
        }
        if (permissionApi != null) {
            DeptDataPermissionRespDTO scope = permissionApi.getDeptDataPermission(user.getId());
            if (scope == null || !Boolean.TRUE.equals(scope.getAll())) {
                throw exception(FORBIDDEN);
            }
        }
        return tenantId;
    }

    /** 分页返回当前企业的脱敏服务账号。 */
    @Override
    public PageResult<Account> page(int page, int size) {
        long tenantId = tenant();
        var result = accounts.selectSummary(new Page<>(page, size), tenantId);
        List<Account> rows = result.getRecords().stream()
                .map(r -> new Account(r.id(), r.serviceType(), r.providerCode(), r.accountCode(), r.enabled(),
                        r.granted(), r.version(), r.usedToday(), r.dailyLimit())).toList();
        return new PageResult<>(rows, result.getTotal());
    }

    /** 查询当前企业指定账号的变更记录。 */
    @Override
    public List<Audit> audit(long id) {
        return accounts.selectAudit(tenant(), id).stream()
                .map(r -> new Audit(r.operatorId(), r.actionCode(), r.versionNo(), r.created())).toList();
    }

    /** 只记录操作信息，禁止将密钥写入审计。 */
    private void record(long tenant, long id, String action) {
        if (accounts.logAction(tenant, id, SecurityFrameworkUtils.getLoginUserId(), action) != 1) {
            throw invalidParamException("接入账号已变更");
        }
    }

    /** 核验供应商配置和企业授权后创建账号。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(Provider provider, String code) {
        doCreate(provider, code, null);
    }

    /** 核验供应商配置和企业授权后创建账号。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(Provider provider, String code, String type) {
        doCreate(provider, code, type);
    }

    /** 创建接入账号核心逻辑，避免同类方法自调用绕过事务代理。 */
    private void doCreate(Provider provider, String code, String type) {
        long tenantId = tenant();
        String service = type == null ? (provider == Provider.OPENAI ? "GPT" : "SMS") : type;
        ProviderCatalog.get(service, provider);
        if (List.of("PAY","ALIPAY").contains(service)) {
            code = "haiyu-rental";
        } else if ("MINI".equals(service)) {
            code = "mini";
        }
        if (accounts.grantTenant(tenantId, provider.name(), true) == null) {
            throw invalidParamException("平台尚未授权该供应商");
        }
        try {
            ProviderAccountDO row = new ProviderAccountDO();
            row.setTenantId(tenantId);
            row.setServiceType(service);
            row.setProviderCode(provider.name());
            row.setAccountCode(code);
            row.setIsEnabled(false);
            if (accounts.insert(row) != 1 || row.getId() == null) {
                throw invalidParamException("创建接入账号失败");
            }
            record(tenantId, row.getId(), "CREATE");
        } catch (DuplicateKeyException ex) {
            throw invalidParamException("同类服务下账号编码已存在");
        }
    }

    /** 解析原生渠道绑定关系。 */
    private Binding binding(long tenantId, long id, boolean lock) {
        ProviderAccountDO row = accounts.account(tenantId, id, lock);
        if (row == null) {
            throw invalidParamException("接入账号不存在");
        }
        return new Binding(ProviderCatalog.get(row.getServiceType(), Provider.valueOf(row.getProviderCode())),
                row.getSecretRef(), row.getExternalAccountRef(), Boolean.TRUE.equals(row.getIsEnabled()));
    }

    /** 新请求使用新版本，历史回执仍须按发起时的版本核验。外部连通性校验前置在加行锁之前执行，避免持行锁等外网。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rotate(long id, ProviderCredentials credentials, Integer expectedVersion) {
        long tenantId = tenant();
        Binding preview = binding(tenantId, id, false);
        ProviderCatalog.validate(preview.entry(), credentials);
        if (preview.enabled() && ("SMS".equals(preview.entry().type()) || "GPT".equals(preview.entry().type()))) {
            if (accounts.reserve(tenantId, preview.entry().provider().name()) != 1) {
                throw invalidParamException("平台未授权或日额度已用完");
            }
            connectionCheck.verify(preview.entry().provider(), tenantId, id, credentials);
        }
        Binding binding = binding(tenantId, id, true);
        if (expectedVersion == null || !Objects.equals(binding.reference(),
                expectedVersion == 0 ? null : "local:v" + expectedVersion)) {
            throw invalidParamException("凭据已被其他管理员更新，请刷新后重试");
        }
        if (accounts.grantTenant(tenantId, binding.entry().provider().name(), false) == null) {
            throw invalidParamException("平台尚未授权该供应商");
        }
        if (List.of("PAY","ALIPAY","MINI").contains(binding.entry().type())) {
            if (binding.external() != null && !binding.external().equals(credentials.apiKey())) {
                throw invalidParamException("已绑定应用或商户，变更身份需先迁移历史业务");
            }
            if (accounts.external(tenantId, id, credentials.apiKey()) != 1) {
                throw invalidParamException("账号已变更");
            }
        }
        boolean live = binding.enabled();
        vault.rotate(tenantId, id, SecurityFrameworkUtils.getLoginUserId(), credentials);
        if (live) {
            applyEnableState(tenantId, id, true, false);
        }
        record(tenantId, id, "ROTATE");
    }

    /** 连接检查只说明当前配置的可用性，不作为交易成功依据。 */
    @Override
    public String verifyConnection(long id) {
        long tenantId = tenant();
        Binding binding = binding(tenantId, id, false);
        try {
            String result = checkBinding(tenantId, id, binding);
            record(tenantId, id, result);
            return result;
        } catch (RuntimeException ex) {
            record(tenantId, id, "FAILED");
            throw ex;
        }
    }

    /** 校验凭据所指商户与现有绑定是否兼容。 */
    private String checkBinding(long tenantId, long id, Binding binding) {
        var entry = binding.entry();
        ProviderCredentials data = vault.load(tenantId, id, binding.reference());
        ProviderCatalog.validate(entry, data);
        if ("PAY".equals(entry.type()) || "NOTICE".equals(entry.type())) {
            String app = "PAY".equals(entry.type()) ? data.field("appId") : data.apiKey();
            if (accounts.countMini(tenantId, app) != 1) {
                throw invalidParamException("请先启用对应 AppID 的微信小程序");
            }
        }
        if (("SMS".equals(entry.type()) || "GPT".equals(entry.type()))
                && accounts.reserve(tenantId, entry.provider().name()) != 1) {
            throw invalidParamException("平台未授权或日额度已用完");
        }
        if ("SMS".equals(entry.type()) || "GPT".equals(entry.type())) {
            connectionCheck.verify(entry.provider(), tenantId, id, data);
            return "CONNECTED";
        }
        return "VALIDATED";
    }

    /** 切换账号并同步原生渠道状态。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setEnabled(long id, boolean enabled) {
        long tenantId = tenant();
        applyEnableState(tenantId, id, enabled, true);
    }

    /** 统一启停账号与原生支付渠道状态；支持在持锁前已完成外部连通性校验时跳过重复调用。 */
    private void applyEnableState(long tenantId, long id, boolean enabled, boolean runExternalCheck) {
        Binding binding = binding(tenantId, id, false);
        String type = binding.entry().type();
        if (enabled) {
            if ("BRIDGE".equals(binding.entry().mode())) {
                connectionCheck.requireBridge(type);
            }
            if (runExternalCheck) {
                checkBinding(tenantId, id, binding);
            } else {
                ProviderCredentials data = vault.load(tenantId, id, binding.reference());
                ProviderCatalog.validate(binding.entry(), data);
                if ("PAY".equals(type) || "NOTICE".equals(type)) {
                    String app = "PAY".equals(type) ? data.field("appId") : data.apiKey();
                    if (accounts.countMini(tenantId, app) != 1) {
                        throw invalidParamException("请先启用对应 AppID 的微信小程序");
                    }
                }
            }
            var active = accounts.lockAccounts(tenantId, type);
            if (active.stream().anyMatch(row -> row.getId() != id && Boolean.TRUE.equals(row.getIsEnabled()))) {
                throw invalidParamException("该服务已有启用账号，请先停用");
            }
            if ("PAY".equals(type) || "ALIPAY".equals(type)) {
                enableChannel(type);
            }
        } else if ("PAY".equals(type) || "ALIPAY".equals(type)) {
            channels.disable("haiyu-rental", "PAY".equals(type) ? "wx_lite" : "alipay_wap");
        }
        int changed = accounts.enable(tenantId, id, enabled, binding.reference());
        if (changed == 0) {
            throw invalidParamException("账号或凭据版本已变更，请刷新");
        }
        record(tenantId, id, enabled ? "ENABLE" : "DISABLE");
    }

    /** 按企业和支付应用启用对应渠道。 */
    private void enableChannel(String type) {
        if (notifyBase == null || !notifyBase.matches("https://[a-zA-Z0-9.:-]+")) {
            throw invalidParamException("请由运维设置 HTTPS 支付通知服务地址");
        }
        String base = notifyBase + "/app-api/haiyu/mini/payment/";
        String code = "PAY".equals(type) ? "wx_lite" : "alipay_wap";
        channels.provision("haiyu-rental", "海域出行", code, base + "notify", base + "refund-notify");
    }

}
