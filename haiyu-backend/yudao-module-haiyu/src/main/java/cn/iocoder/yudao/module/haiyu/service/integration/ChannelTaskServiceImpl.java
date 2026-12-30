package cn.iocoder.yudao.module.haiyu.service.integration;

import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.module.haiyu.api.integration.MessageReceiptApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ChannelTaskMapper;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 按企业核验任务及其凭据版本，重试操作与审计必须同事务。 */
@Service
@RequiredArgsConstructor
public class ChannelTaskServiceImpl implements ChannelTaskService {

    private final MessageReceiptApi messages;
    private final ChannelTaskMapper mapper;
    private final PermissionApi permissions;
    private final ProviderRuntime runtime;

    /** 验证当前员工拥有全企业数据权限。 */
    private long enterprise() {
        long tenant = runtime.tenant();
        var scope = permissions.getDeptDataPermission(SecurityFrameworkUtils.getLoginUserId());
        require(scope != null && Boolean.TRUE.equals(scope.getAll()), "渠道处置需要全企业数据权限");
        return tenant;
    }

    /** 按本租户游标读取渠道待办，不暴露凭据内容。 */
    @Override
    public List<Task> jobs(long after) {
        return mapper.selectTasks(enterprise(), after).stream()
                .map(row -> new Task(row.id(), row.number(), row.status(), row.service() + " / " + row.action()
                        + " / " + row.version() + " / 尝试 " + row.attempts() + " 次"))
                .toList();
    }

    /** 核对任务版本和状态，重置到期调度并同步记录操作人。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void retry(long id, String reason) {
        long tenant = enterprise();
        // 消息只允许明确拒绝后的专用重试路径，通用调度不能重置送达状态。
        if (messages.allowRetry(id, reason)) {
            return;
        }
        require(mapper.resetDue(tenant, id) == 1, "请核对当前版本、渠道处理状态和重试时间");
        require(mapper.insertAudit(tenant, SecurityFrameworkUtils.getLoginUserId(), id, reason) == 1,
                "渠道任务审计写入失败");
    }
}
