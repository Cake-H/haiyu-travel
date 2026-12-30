package cn.iocoder.yudao.module.haiyu.controller.admin.store;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StorePageReqVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StoreRespVO;
import cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StoreSaveReqVO;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/** 管理后台 - 海域门店。 */
@Tag(name = "管理后台 - 海域门店")
@RestController
@RequestMapping("/haiyu/store")
@Validated
@RequiredArgsConstructor
public class StoreController {

    private final StoreService storeService;

    /** 分页查询门店。 */
    @GetMapping("/page")
    @Operation(summary = "分页查询门店")
    @PreAuthorize("@ss.hasPermission('haiyu:store:query')")
    public CommonResult<PageResult<StoreRespVO>> getStorePage(@Valid StorePageReqVO req) {
        return success(BeanUtils.toBean(storeService.getPage(req), StoreRespVO.class));
    }

    /** 查询门店详情。 */
    @GetMapping("/get")
    @Operation(summary = "查询门店详情")
    @PreAuthorize("@ss.hasPermission('haiyu:store:query')")
    public CommonResult<StoreRespVO> getStore(@RequestParam("id") @Positive Long id) {
        return success(BeanUtils.toBean(storeService.getStore(id), StoreRespVO.class));
    }

    /** 新增门店。 */
    @PostMapping("/create")
    @Operation(summary = "新增门店")
    @PreAuthorize("@ss.hasPermission('haiyu:store:create')")
    public CommonResult<Long> createStore(@Valid @RequestBody StoreSaveReqVO req) {
        return success(storeService.createStore(req));
    }

    /** 更新门店。 */
    @PutMapping("/update")
    @Operation(summary = "更新门店")
    @PreAuthorize("@ss.hasPermission('haiyu:store:update')")
    public CommonResult<Boolean> updateStore(@RequestParam("id") @Positive Long id,
                                             @Valid @RequestBody StoreSaveReqVO req) {
        storeService.updateStore(id, req);
        return success(true);
    }

}
