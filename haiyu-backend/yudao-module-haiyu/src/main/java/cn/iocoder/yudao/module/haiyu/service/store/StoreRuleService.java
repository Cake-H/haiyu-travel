package cn.iocoder.yudao.module.haiyu.service.store;

import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StoreDeliveryRuleVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StoreServiceHourVO;

import java.util.List;

/** 维护门店营业时段与上门配送规则。 */
public interface StoreRuleService {

    /** 查询授权门店全部有效营业与服务时段。 */
    List<StoreServiceHourVO> listServiceHours(long storeId);

    /** 全量替换授权门店的营业与服务时段配置。 */
    void replaceServiceHours(long storeId, List<StoreServiceHourVO> items);

    /** 查询授权门店全部有效上门配送规则。 */
    List<StoreDeliveryRuleVO> listDeliveryRules(long storeId);

    /** 新增或更新授权门店的上门配送规则。 */
    void saveDeliveryRule(long storeId, StoreDeliveryRuleVO rule);

    /** 逻辑删除授权门店的指定上门配送规则。 */
    void deleteDeliveryRule(long storeId, long ruleId);
}
