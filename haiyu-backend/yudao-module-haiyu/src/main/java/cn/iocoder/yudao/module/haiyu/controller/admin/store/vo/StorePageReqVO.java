package cn.iocoder.yudao.module.haiyu.controller.admin.store.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Schema(description = "管理后台 - 门店分页请求")
@Data
@EqualsAndHashCode(callSuper = true)
public class StorePageReqVO extends PageParam {

    @Pattern(regexp = "[A-Za-z0-9_-]{1,32}")
    @Schema(description = "门店编码")
    private String storeCode;

    @Min(1)
    @Max(3)
    @Schema(description = "门店状态，1 营业，2 停用，3 已合并")
    private Integer status;

}
