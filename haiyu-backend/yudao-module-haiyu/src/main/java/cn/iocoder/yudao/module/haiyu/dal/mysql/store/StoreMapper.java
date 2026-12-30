package cn.iocoder.yudao.module.haiyu.dal.mysql.store;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StorePageReqVO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.enums.store.StoreStatusEnum;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Set;

@Mapper
public interface StoreMapper extends BaseMapperX<StoreDO> {

    /** 按当前租户和授权部门分页。 */
    default PageResult<StoreDO> selectStorePage(Long tenantId, Set<Long> orgIds, StorePageReqVO req, String storeCode) {
        return selectPage(req, queryScope(tenantId, orgIds)
                .eqIfPresent(StoreDO::getStoreCode, storeCode)
                .eqIfPresent(StoreDO::getStatus, req.getStatus())
                .orderByDesc(StoreDO::getId));
    }

    /** 仅列举可见的营业和停用门店。 */
    default List<StoreDO> selectWorkspaceStores(Long tenantId, Set<Long> orgIds) {
        if (orgIds != null && orgIds.isEmpty()) {
            return List.of();
        }
        return selectList(queryScope(tenantId, orgIds)
                .select(StoreDO::getId, StoreDO::getStoreName, StoreDO::getTimeZone, StoreDO::getStatus)
                .in(StoreDO::getStatus, StoreStatusEnum.OPEN.getStatus(), StoreStatusEnum.DISABLED.getStatus())
                .orderByAsc(StoreDO::getStatus, StoreDO::getId));
    }

    /** 读取授权范围内的门店。 */
    default StoreDO selectStore(Long tenantId, Set<Long> orgIds, Long id) {
        return selectOne(queryScope(tenantId, orgIds).eq(StoreDO::getId, id));
    }

    /** 写事务内按租户和组织范围加行锁。 */
    default StoreDO selectStoreForUpdate(Long tenantId, Set<Long> orgIds, Long id) {
        return selectOne(queryScope(tenantId, orgIds).eq(StoreDO::getId, id).last("FOR UPDATE"));
    }

    /** 按原组织条件更新，调用方校验影响行数。 */
    default int updateStore(StoreDO store, Long previousOrgId) {
        return update(null, new LambdaUpdateWrapper<StoreDO>()
                .eq(StoreDO::getTenantId, store.getTenantId())
                .eq(StoreDO::getId, store.getId())
                .eq(StoreDO::getOrgId, previousOrgId)
                .ne(StoreDO::getStatus, StoreStatusEnum.MERGED.getStatus())
                .set(StoreDO::getOrgId, store.getOrgId())
                .set(StoreDO::getStoreCode, store.getStoreCode())
                .set(StoreDO::getStoreName, store.getStoreName())
                .set(StoreDO::getCityCode, store.getCityCode())
                .set(StoreDO::getTimeZone, store.getTimeZone())
                .set(StoreDO::getAddress, store.getAddress())
                .set(StoreDO::getTelephone, store.getTelephone())
                .set(StoreDO::getLatitude, store.getLatitude())
                .set(StoreDO::getLongitude, store.getLongitude())
                .set(StoreDO::getIsDeliverySupported, store.getIsDeliverySupported())
                .set(StoreDO::getPickupGuide, store.getPickupGuide())
                .set(StoreDO::getStatus, store.getStatus()));
    }

    private LambdaQueryWrapperX<StoreDO> queryScope(Long tenantId, Set<Long> orgIds) {
        LambdaQueryWrapperX<StoreDO> query = new LambdaQueryWrapperX<>();
        query.eq(StoreDO::getTenantId, tenantId);
        // null 表示本租户全部门权限。空集合应返回空结果。
        if (orgIds != null) {
            if (orgIds.isEmpty()) {
                query.apply("1 = 0");
            } else {
                query.in(StoreDO::getOrgId, orgIds);
            }
        }
        return query;
    }

}
