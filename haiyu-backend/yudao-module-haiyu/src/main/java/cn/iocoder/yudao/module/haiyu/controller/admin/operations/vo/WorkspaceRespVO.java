package cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "经营工作台，布尔字段表示授权范围")
public record WorkspaceRespVO(boolean fleet, boolean available, boolean orders, boolean tickets,
                              List<Branch> branches) {

    @Schema(description = "门店当地营业日和经营数据，无权限的计数为空")
    public record Branch(String name, boolean active, String date, Long available, Long orders,
                         Long pickup, Long returns, Long preparation, Long tickets) {
    }
}
