package cn.iocoder.yudao.module.haiyu.service.store;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StorePageReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StoreSaveReqVO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;

import java.util.List;

/** 仅面向本租户后台员工。其他业务域按此服务校验门店访问范围。 */
public interface StoreService {

    /** 按当前员工组织范围分页，空范围不可退化为全量。 */
    PageResult<StoreDO> getPage(StorePageReqVO req);

    /** 查询可见的营业及停用门店，保留未完成的待办。 */
    List<StoreDO> getWorkspaceStores();

    /** 校验并返回可见门店，不区分不存在与无权访问。 */
    StoreDO getStore(Long id);

    /** 校验目标组织后创建，返回门店编号。 */
    Long createStore(StoreSaveReqVO req);

    /** 锁定原门店，分别校验原组织和目标组织。 */
    void updateStore(Long id, StoreSaveReqVO req);

    /** 在调用方写事务内按当前组织范围锁定门店，直到业务写入结束，阻止并发改绑。 */
    StoreDO lockStore(Long id);

}
