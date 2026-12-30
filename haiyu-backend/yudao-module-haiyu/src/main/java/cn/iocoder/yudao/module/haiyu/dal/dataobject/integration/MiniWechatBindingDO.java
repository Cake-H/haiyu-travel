package cn.iocoder.yudao.module.haiyu.dal.dataobject.integration;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName(value = "sys_mini_wechat_binding", excludeProperty = {"createTime", "updateTime", "creator", "updater", "deleted"})
public class MiniWechatBindingDO extends TenantBaseDO {

    @TableId
    private Long id;
    private Long accountId;
    private Long memberId;
    private String openId;

}
