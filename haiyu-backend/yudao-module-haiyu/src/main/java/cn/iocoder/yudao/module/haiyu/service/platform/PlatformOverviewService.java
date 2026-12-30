package cn.iocoder.yudao.module.haiyu.service.platform;

import cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo.PlatformGrantReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo.PlatformGrantRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.platform.vo.PlatformOverviewRespVO;

import java.util.List;

/** 仅限平台所有者，聚合查询不返回账号凭据。 */
public interface PlatformOverviewService {

    /** 汇总平台企业运行概况。 */
    PlatformOverviewRespVO overview();

    /** 为指定企业补齐缺失的业务配置，不覆盖企业已有设置。 */
    void initializeBusiness(long tenantId);

    /** 查看企业已获得的服务能力。 */
    List<PlatformGrantRespVO> grants(long tenantId);

    /** 调整目标企业的服务授权范围。 */
    void grant(PlatformGrantReqVO request);
}
