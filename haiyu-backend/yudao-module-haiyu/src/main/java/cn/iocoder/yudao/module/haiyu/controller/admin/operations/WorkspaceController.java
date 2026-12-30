package cn.iocoder.yudao.module.haiyu.controller.admin.operations;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.WorkspaceRespVO;
import cn.iocoder.yudao.module.haiyu.service.operations.WorkspaceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 管理后台 - 工作台。 */
@Tag(name = "管理后台 - 工作台")
@RestController
@RequestMapping("/haiyu/operations")
@RequiredArgsConstructor
@Validated
public class WorkspaceController {

    private final WorkspaceService workspace;

    /** 查询经营数据和门店待办。 */
    @Operation(summary = "查询经营数据和门店待办")
    @GetMapping("/workspace")
    @PreAuthorize("@ss.hasPermission('haiyu:store:query')")
    public CommonResult<WorkspaceRespVO> overview(HttpServletResponse response) {
        response.setHeader("Cache-Control", "private, no-store");
        return CommonResult.success(workspace.overview());
    }
}
