package cn.iocoder.yudao.module.haiyu.dal.mysql.operations;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.operations.StoreOrderDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface StoreOrderMapper extends BaseMapperX<StoreOrderDO> {

    default PageResult<StoreOrderDO> selectStorePage(long tenantId, long storeId, PageParam page,
            Integer status) {
        return selectPage(page, new LambdaQueryWrapperX<StoreOrderDO>()
                .eq(StoreOrderDO::getTenantId, tenantId)
                .eq(StoreOrderDO::getStoreId, storeId)
                .eqIfPresent(StoreOrderDO::getStatus, status)
                .orderByDesc(StoreOrderDO::getId));
    }
}
