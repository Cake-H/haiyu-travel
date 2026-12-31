package cn.iocoder.yudao.module.haiyu.service.store;

import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StoreDeliveryRuleVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StoreServiceHourVO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.store.StoreRuleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 维护门店营业时段与上门配送规则，所有操作先经 StoreService 校验门店数据范围。 */
@Service
@RequiredArgsConstructor
public class StoreRuleServiceImpl implements StoreRuleService {

    private final StoreService storeService;
    private final StoreRuleMapper ruleMapper;

    /** 查询授权门店的营业与服务时段。 */
    @Override
    public List<StoreServiceHourVO> listServiceHours(long storeId) {
        StoreDO store = storeService.getStore(storeId);
        return ruleMapper.selectServiceHours(store.getTenantId(), storeId).stream()
                .map(row -> new StoreServiceHourVO(row.id(), row.serviceType(), row.weekdayNo(),
                        row.startMinute(), row.endMinute()))
                .toList();
    }

    /** 校验时段起止与不重复后，替换授权门店的营业与服务时段。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void replaceServiceHours(long storeId, List<StoreServiceHourVO> items) {
        StoreDO store = storeService.getStore(storeId);
        List<StoreServiceHourVO> safeItems = items == null ? List.of() : items;
        if (safeItems.size() > 112) {
            throw invalidParamException("单门店营业时段条数不能超过 112 条");
        }
        Set<String> seenKeys = new HashSet<>();
        for (StoreServiceHourVO item : safeItems) {
            validateServiceHour(item, seenKeys);
        }
        ruleMapper.softDeleteServiceHours(store.getTenantId(), storeId);
        for (StoreServiceHourVO item : safeItems) {
            ruleMapper.upsertServiceHour(store.getTenantId(), storeId, item.serviceType(),
                    item.weekdayNo(), item.startMinute(), item.endMinute());
        }
    }

    /** 查询授权门店的上门配送规则。 */
    @Override
    public List<StoreDeliveryRuleVO> listDeliveryRules(long storeId) {
        StoreDO store = storeService.getStore(storeId);
        return ruleMapper.selectDeliveryRules(store.getTenantId(), storeId).stream()
                .map(row -> new StoreDeliveryRuleVO(row.id(), row.ruleCode(), row.serviceType(),
                        row.minDistanceMeter(), row.maxDistanceMeter(), row.feeCent(),
                        row.freeOrderAmountCent(), row.priority(), Integer.valueOf(1).equals(row.enabled())))
                .toList();
    }

    /** 校验距离上下限后新增或更新门店配送规则。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveDeliveryRule(long storeId, StoreDeliveryRuleVO rule) {
        StoreDO store = storeService.getStore(storeId);
        if (rule.maxDistanceMeter() != null && rule.maxDistanceMeter() <= rule.minDistanceMeter()) {
            throw invalidParamException("最大配送距离必须大于最小配送距离");
        }
        int enabled = Boolean.TRUE.equals(rule.enabled()) ? 1 : 0;
        String code = rule.ruleCode().trim().toUpperCase(Locale.ROOT);
        try {
            if (rule.id() == null) {
                ruleMapper.insertDeliveryRule(store.getTenantId(), storeId, code, rule.serviceType(),
                        rule.minDistanceMeter(), rule.maxDistanceMeter(), rule.feeCent(),
                        rule.freeOrderAmountCent(), rule.priority(), enabled);
            } else {
                int updated = ruleMapper.updateDeliveryRule(store.getTenantId(), storeId, rule.id(),
                        rule.serviceType(), rule.minDistanceMeter(), rule.maxDistanceMeter(),
                        rule.feeCent(), rule.freeOrderAmountCent(), rule.priority(), enabled);
                if (updated != 1) {
                    throw invalidParamException("配送规则不存在或已删除");
                }
            }
        } catch (DuplicateKeyException ex) {
            throw invalidParamException("门店下已存在相同规则编码");
        }
    }

    /** 逻辑删除授权门店的配送规则。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteDeliveryRule(long storeId, long ruleId) {
        StoreDO store = storeService.getStore(storeId);
        if (ruleMapper.softDeleteDeliveryRule(store.getTenantId(), storeId, ruleId) != 1) {
            throw invalidParamException("配送规则不存在或已删除");
        }
    }

    /** 校验单条时段的起止分钟顺序与唯一键冲突。 */
    private void validateServiceHour(StoreServiceHourVO item, Set<String> seenKeys) {
        if (item.startMinute() >= item.endMinute() || item.endMinute() > 1440) {
            throw invalidParamException("时段结束时间必须晚于开始时间且不超过 24:00");
        }
        String key = item.serviceType() + ":" + item.weekdayNo() + ":" + item.startMinute();
        if (!seenKeys.add(key)) {
            throw invalidParamException("同类型同星期的起始分钟存在重复配置");
        }
    }
}
