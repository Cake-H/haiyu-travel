package cn.iocoder.yudao.module.haiyu.framework.datapermission;

import cn.iocoder.yudao.framework.common.biz.system.permission.PermissionCommonApi;
import cn.iocoder.yudao.framework.datapermission.core.rule.dept.DeptDataPermissionRuleCustomizer;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import com.baomidou.mybatisplus.annotation.TableName;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** org_store.org_id 映射 system_dept.id，核心业务表的 store_id 通过 StoreDataPermissionRule 关联授权门店。 */
@Configuration(proxyBeanMethods = false)
public class HaiyuDataPermissionConfiguration {

    @Bean
    public DeptDataPermissionRuleCustomizer haiyuStoreDataPermissionRuleCustomizer() {
        return rule -> rule.addDeptColumn(StoreDO.class.getAnnotation(TableName.class).value(), "org_id");
    }

    @Bean
    public StoreDataPermissionRule haiyuStoreDataPermissionRule(PermissionCommonApi permissionApi) {
        return new StoreDataPermissionRule(permissionApi);
    }
}
