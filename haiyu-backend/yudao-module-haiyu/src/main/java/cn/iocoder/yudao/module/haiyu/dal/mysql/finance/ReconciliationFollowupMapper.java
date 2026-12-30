package cn.iocoder.yudao.module.haiyu.dal.mysql.finance;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.finance.ReconciliationFollowupDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Set;
import java.util.stream.Collectors;

/** 补充证据只追加，批次锁由对账服务持有。 */
@Mapper
public interface ReconciliationFollowupMapper extends BaseMapperX<ReconciliationFollowupDO> {

    /** 查询本批次已追加的证据键，不读取其他租户或原始凭证。 */
    default Set<String> evidenceKeys(long tenant, long batch) {
        return selectList(new LambdaQueryWrapperX<ReconciliationFollowupDO>()
                .select(ReconciliationFollowupDO::getEvidenceKey)
                .eq(ReconciliationFollowupDO::getTenantId, tenant)
                .eq(ReconciliationFollowupDO::getBatchId, batch))
                .stream().map(ReconciliationFollowupDO::getEvidenceKey).collect(Collectors.toSet());
    }
}
