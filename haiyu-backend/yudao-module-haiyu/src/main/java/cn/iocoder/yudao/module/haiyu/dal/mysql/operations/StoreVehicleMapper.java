package cn.iocoder.yudao.module.haiyu.dal.mysql.operations;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.operations.StoreVehicleDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface StoreVehicleMapper extends BaseMapperX<StoreVehicleDO> {

    default PageResult<StoreVehicleDO> selectStorePage(long tenantId, long storeId, PageParam page,
            Integer status) {
        return selectPage(page, new LambdaQueryWrapperX<StoreVehicleDO>()
                .eq(StoreVehicleDO::getTenantId, tenantId)
                .eq(StoreVehicleDO::getStoreId, storeId)
                .eqIfPresent(StoreVehicleDO::getStatus, status)
                .orderByDesc(StoreVehicleDO::getId));
    }
}
