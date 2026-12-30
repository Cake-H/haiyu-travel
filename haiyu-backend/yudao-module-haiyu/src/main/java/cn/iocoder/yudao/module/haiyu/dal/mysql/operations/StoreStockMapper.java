package cn.iocoder.yudao.module.haiyu.dal.mysql.operations;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.operations.StoreStockDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDate;

@Mapper
public interface StoreStockMapper extends BaseMapperX<StoreStockDO> {

    default PageResult<StoreStockDO> selectStorePage(long tenantId, long storeId, PageParam page,
            Integer status, LocalDate stockDate) {
        return selectPage(page, new LambdaQueryWrapperX<StoreStockDO>()
                .eq(StoreStockDO::getTenantId, tenantId)
                .eq(StoreStockDO::getStoreId, storeId)
                .eq(StoreStockDO::getStockDate, stockDate)
                .eqIfPresent(StoreStockDO::getStockStatus, status)
                .orderByDesc(StoreStockDO::getId));
    }
}
