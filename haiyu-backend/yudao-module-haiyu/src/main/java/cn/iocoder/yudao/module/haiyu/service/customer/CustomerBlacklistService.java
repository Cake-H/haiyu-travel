package cn.iocoder.yudao.module.haiyu.service.customer;

import cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo.CustomerBlacklistCreateReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo.CustomerBlacklistLiftReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.customer.vo.CustomerBlacklistRespVO;

import java.util.List;

/** 客户风控黑名单管理服务。 */
public interface CustomerBlacklistService {

    /** 查询当前租户下的客户黑名单记录。 */
    List<CustomerBlacklistRespVO> list(Long customerId, Boolean activeOnly, String reasonCode, long after);

    /** 新增客户风控黑名单记录。 */
    void create(CustomerBlacklistCreateReqVO req);

    /** 解除生效中的客户黑名单记录。 */
    void lift(CustomerBlacklistLiftReqVO req);
}
