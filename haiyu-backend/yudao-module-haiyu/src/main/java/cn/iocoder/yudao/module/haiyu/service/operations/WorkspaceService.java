package cn.iocoder.yudao.module.haiyu.service.operations;

import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.WorkspaceRespVO;

/** 按当前账号范围汇总经营指标。无权读取的计数保持为空。 */
public interface WorkspaceService {

    /** 按当前员工可见门店和功能权限组装工作台。 */
    WorkspaceRespVO overview();
}
