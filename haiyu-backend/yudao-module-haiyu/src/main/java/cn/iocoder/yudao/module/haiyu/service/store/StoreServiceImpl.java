package cn.iocoder.yudao.module.haiyu.service.store;

import org.springframework.transaction.annotation.Propagation;
import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StorePageReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StoreSaveReqVO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.store.StoreMapper;
import cn.iocoder.yudao.module.haiyu.enums.store.StoreStatusEnum;
import cn.iocoder.yudao.module.system.api.dept.DeptApi;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.UNAUTHORIZED;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.STORE_CODE_DUPLICATE;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.STORE_NOT_FOUND;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.STORE_TIME_ZONE_INVALID;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.STORE_UPDATE_CONFLICT;

/** 维护门店基本信息与部门归属。 */
@Service
@RequiredArgsConstructor
public class StoreServiceImpl implements StoreService {

    private final StoreMapper storeMapper;
    private final DeptApi deptApi;
    private final PermissionApi permissionApi;

    /** 根据当前员工可见组织分页查询门店。 */
    @Override
    public PageResult<StoreDO> getPage(StorePageReqVO req) {
        StoreScope scope = currentScope();
        String storeCode = req.getStoreCode();
        return storeMapper.selectStorePage(scope.tenantId(), scope.orgIds(), req,
                storeCode == null ? null : storeCode.toUpperCase(Locale.ROOT));
    }

    /** 限定工作台的门店集合，汇总查询沿用这一范围。 */
    @Override
    public List<StoreDO> getWorkspaceStores() {
        StoreScope scope = currentScope();
        return storeMapper.selectWorkspaceStores(scope.tenantId(), scope.orgIds());
    }

    /** 在员工组织范围内定位单个门店。 */
    @Override
    public StoreDO getStore(Long id) {
        return requireStore(currentScope(), id);
    }

    /** 检查目标部门权限后创建门店。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createStore(StoreSaveReqVO req) {
        StoreScope scope = currentScope();
        StoreDO store = toStore(scope, req);
        try {
            if (storeMapper.insert(store) != 1) {
                throw exception(STORE_UPDATE_CONFLICT);
            }
        } catch (DuplicateKeyException ex) {
            throw exception(STORE_CODE_DUPLICATE);
        }
        return store.getId();
    }

    /** 锁定门店并分别核验原部门和目标部门。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStore(Long id, StoreSaveReqVO req) {
        StoreScope scope = currentScope();
        StoreDO current = storeMapper.selectStoreForUpdate(scope.tenantId(), scope.orgIds(), id);
        if (current == null) {
            throw exception(STORE_NOT_FOUND);
        }
        if (Objects.equals(current.getStatus(), StoreStatusEnum.MERGED.getStatus())) {
            throw exception(STORE_UPDATE_CONFLICT);
        }

        StoreDO store = toStore(scope, req);
        store.setId(id);
        try {
            if (storeMapper.updateStore(store, current.getOrgId()) != 1) {
                throw exception(STORE_UPDATE_CONFLICT);
            }
        } catch (DuplicateKeyException ex) {
            throw exception(STORE_CODE_DUPLICATE);
        }
    }

    /** 核对门店存在性及其组织归属。 */
    private StoreDO requireStore(StoreScope scope, Long id) {
        StoreDO store = storeMapper.selectStore(scope.tenantId(), scope.orgIds(), id);
        if (store == null) {
            throw exception(STORE_NOT_FOUND);
        }
        return store;
    }

    /** 转换门店持久化对象和业务数据。 */
    private StoreDO toStore(StoreScope scope, StoreSaveReqVO req) {
        Long orgId = req.getOrgId();
        if (scope.orgIds() != null && !scope.orgIds().contains(orgId)) {
            throw exception(FORBIDDEN);
        }
        deptApi.validateDeptList(Set.of(orgId));
        if (!ZoneId.getAvailableZoneIds().contains(req.getTimeZone())) {
            throw exception(STORE_TIME_ZONE_INVALID);
        }

        StoreDO store = BeanUtils.toBean(req, StoreDO.class);
        store.setTenantId(scope.tenantId());
        store.setStoreCode(req.getStoreCode().toUpperCase(Locale.ROOT));
        return store;
    }

    /** 计算当前员工的部门访问范围。 */
    private StoreScope currentScope() {
        LoginUser user = SecurityFrameworkUtils.getLoginUser();
        if (user == null || user.getId() == null) {
            throw exception(UNAUTHORIZED);
        }
        Long tenantId = TenantContextHolder.getTenantId();
        // 门店维护仅在员工本租户内执行，平台代访走独立授权流程。
        if (tenantId == null || TenantContextHolder.isIgnore() || user.getVisitTenantId() != null
                || !Objects.equals(tenantId, user.getTenantId())
                || !Objects.equals(user.getUserType(), UserTypeEnum.ADMIN.getValue())) {
            throw exception(FORBIDDEN);
        }
        DeptDataPermissionRespDTO permission = permissionApi.getDeptDataPermission(user.getId());
        if (permission == null) {
            throw exception(FORBIDDEN);
        }
        Set<Long> orgIds = permission.getDeptIds() == null ? Set.of() : permission.getDeptIds();
        return new StoreScope(tenantId, Boolean.TRUE.equals(permission.getAll()) ? null : orgIds);
    }

    private record StoreScope(Long tenantId, Set<Long> orgIds) {
    }

    /** 门店先于资金单加锁，授权失败与记录不存在使用同一错误。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public StoreDO lockStore(Long id) {
        StoreScope scope = currentScope();
        StoreDO store = storeMapper.selectStoreForUpdate(scope.tenantId(), scope.orgIds(), id);
        if (store == null) {
            throw exception(STORE_NOT_FOUND);
        }
        return store;
    }

}
