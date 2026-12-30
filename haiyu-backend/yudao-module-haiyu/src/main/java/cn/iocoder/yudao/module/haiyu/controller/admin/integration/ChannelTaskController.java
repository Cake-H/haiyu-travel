package cn.iocoder.yudao.module.haiyu.controller.admin.integration;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.service.integration.ChannelTaskService;
import cn.iocoder.yudao.module.haiyu.service.integration.ChannelTaskService.Task;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 管理后台 - 海域渠道任务。 */
@Tag(name = "管理后台 - 海域渠道任务")
@RestController
@RequestMapping("/haiyu/review")
@RequiredArgsConstructor
@Validated
public class ChannelTaskController {

    private final ChannelTaskService tasks;

    public record Retry(@jakarta.validation.constraints.Positive long id,
                        @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 240)
                        String reason) {
    }

    /** 查询渠道任务。 */
    @Operation(summary = "查询渠道任务")
    @GetMapping("/jobs")
    @PreAuthorize("@ss.hasPermission('haiyu:review:dispatch') and @ss.hasPermission('haiyu:provider:update')")
    public CommonResult<List<Task>> jobs(@RequestParam(defaultValue="0") long after) {
        return success(tasks.jobs(after));
    }

    /** 重试渠道任务。 */
    @Operation(summary = "重试渠道任务")
    @PostMapping("/retry")
    @PreAuthorize("@ss.hasPermission('haiyu:review:dispatch') and @ss.hasPermission('haiyu:provider:update')")
    public CommonResult<Boolean> retry(@Valid @RequestBody Retry form) {
        tasks.retry(form.id(), form.reason());
        return success(true);
    }
}
