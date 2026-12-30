package cn.iocoder.yudao.module.haiyu.controller.app.mini;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.haiyu.service.mini.customer.MiniCenterService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 海域小程序 · 消息与活动。 */
@Tag(name = "海域小程序 · 消息与活动")
@RestController
@RequestMapping("/haiyu/mini/center")
@RequiredArgsConstructor
@Validated
public class MiniCenterController {

    private final MiniCenterService service;

    /** 查询可见通知。 */
    @Operation(summary = "查询可见通知")
    @GetMapping("/notices")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<List<MiniCenterService.Notice>> notices(@RequestParam(required = false) @Positive Long storeId) {
        return success(service.notices(storeId));
    }

    /** 将指定通知标为已读。 */
    @Operation(summary = "将指定通知标为已读")
    @PostMapping("/read")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> read(@Valid @RequestBody MiniCenterService.Read form) {
        service.read(form);
        return success(true);
    }

    /** 查询门店活动。 */
    @Operation(summary = "查询门店活动")
    @GetMapping("/campaigns")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<List<MiniCenterService.Campaign>> campaigns(@RequestParam @Positive long storeId) {
        return success(service.campaigns(storeId));
    }

    /** 查看门店待办队列。 */
    @Operation(summary = "查看门店待办队列")
    @GetMapping("/queue")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<List<MiniCenterService.Item>> queue(@RequestParam @Positive long storeId) {
        return success(service.queue(storeId));
    }
}
