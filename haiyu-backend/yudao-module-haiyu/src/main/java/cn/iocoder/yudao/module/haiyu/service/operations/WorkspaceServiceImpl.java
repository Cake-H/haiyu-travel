package cn.iocoder.yudao.module.haiyu.service.operations;

import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.WorkspaceRespVO.Branch;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.WorkspaceRespVO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.operations.WorkspaceMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.report.StoreBusinessDay;
import cn.iocoder.yudao.module.haiyu.enums.store.StoreStatusEnum;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 按门店数据范围汇总经营指标及待办。 */
@Service
@RequiredArgsConstructor
public class WorkspaceServiceImpl implements WorkspaceService {

    private static final int BATCH_SIZE = 500;

    private final StoreService stores;
    private final SecurityFrameworkService security;
    private final WorkspaceMapper mapper;

    /** 区分无权查看和实际为零，页面据此决定是否展示对应指标。 */
    @Override
    @Transactional(readOnly = true)
    public WorkspaceRespVO overview() {
        List<StoreDO> scope = stores.getWorkspaceStores();
        long tenant = TenantContextHolder.getRequiredTenantId();
        boolean fleet = security.hasPermission("haiyu:operations:fleet");
        boolean available = fleet && security.hasPermission("haiyu:operations:stock");
        boolean orders = security.hasPermission("haiyu:operations:order");
        boolean tickets = security.hasPermission("haiyu:operations:ticket-summary");
        Instant now = Instant.now();
        List<Branch> result = new ArrayList<>();
        // 门店日界按 IANA 时区分别转换为 UTC，使用左闭右开区间，避免跨日重复计数。
        for (var group : scope.stream().collect(Collectors.groupingBy(StoreDO::getTimeZone)).entrySet()) {
            ZoneId zone = ZoneId.of(group.getKey());
            LocalDate day = now.atZone(zone).toLocalDate();
            List<StoreDO> list = group.getValue();
            for (int i = 0; i < list.size(); i += BATCH_SIZE) {
                List<StoreDO> batch = list.subList(i, Math.min(i + BATCH_SIZE, list.size()));
                StoreBusinessDay period = StoreBusinessDay.of(day, zone);
                WorkspaceMapper.Scope params = new WorkspaceMapper.Scope(tenant,
                        batch.stream().map(StoreDO::getId).toList(), day,
                        LocalDateTime.ofInstant(now, ZoneOffset.UTC), period.start(), period.end());
                Map<Long, Long> cars = available ? counts(mapper.selectAvailable(params)) : null;
                Map<Long, Long> created = orders ? counts(mapper.selectCreated(params)) : null;
                Map<Long, Long> pickup = orders ? counts(mapper.selectPickup(params)) : null;
                Map<Long, Long> returns = orders ? counts(mapper.selectReturns(params)) : null;
                Map<Long, Long> prep = fleet ? counts(mapper.selectPreparation(params)) : null;
                Map<Long, Long> pending = tickets ? counts(mapper.selectTickets(params)) : null;
                for (StoreDO store : batch) {
                    long id = store.getId();
                    boolean active = StoreStatusEnum.OPEN.getStatus().equals(store.getStatus());
                    result.add(new Branch(store.getStoreName(), active, day.toString(),
                            available && !active ? Long.valueOf(0) : count(cars, id), count(created, id),
                            count(pickup, id), count(returns, id), count(prep, id), count(pending, id)));
                }
            }
        }
        return new WorkspaceRespVO(fleet, available, orders, tickets, result);
    }

    // null 表示未授权，不能和已授权的零条记录混淆。

    /** 按授权范围计算单项经营指标。 */
    private static Long count(Map<Long, Long> values, long id) {
        return values == null ? null : values.getOrDefault(id, 0L);
    }

    /** 批量整理可见门店的指标，未授权项目保持不可见。 */
    private Map<Long, Long> counts(List<WorkspaceMapper.StoreCount> rows) {
        return rows.stream().collect(Collectors.toMap(WorkspaceMapper.StoreCount::storeId,
                WorkspaceMapper.StoreCount::amount));
    }
}
