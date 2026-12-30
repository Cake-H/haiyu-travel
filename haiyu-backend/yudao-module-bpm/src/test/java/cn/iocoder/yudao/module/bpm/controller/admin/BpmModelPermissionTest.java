package cn.iocoder.yudao.module.bpm.controller.admin;

import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.module.bpm.controller.admin.definition.BpmModelController;
import cn.iocoder.yudao.module.bpm.service.definition.BpmCategoryService;
import cn.iocoder.yudao.module.bpm.service.definition.BpmFormService;
import cn.iocoder.yudao.module.bpm.service.definition.BpmModelService;
import cn.iocoder.yudao.module.bpm.service.definition.BpmProcessDefinitionService;
import cn.iocoder.yudao.module.system.api.dept.DeptApi;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 通过原生方法鉴权代理检查模型查询和排序。 */
class BpmModelPermissionTest {

    @Configuration
    @EnableMethodSecurity
    static class Config {
    }

    @Test
    void restrictedActionsRequireTheirOwnPermission() {
        try (var context = new AnnotationConfigApplicationContext()) {
            var security = mock(SecurityFrameworkService.class);
            var models = mock(BpmModelService.class);
            context.registerBean("ss", SecurityFrameworkService.class, () -> security);
            context.registerBean(BpmModelService.class, () -> models);
            context.registerBean(BpmFormService.class, () -> mock(BpmFormService.class));
            context.registerBean(BpmCategoryService.class, () -> mock(BpmCategoryService.class));
            context.registerBean(BpmProcessDefinitionService.class, () -> mock(BpmProcessDefinitionService.class));
            context.registerBean(AdminUserApi.class, () -> mock(AdminUserApi.class));
            context.registerBean(DeptApi.class, () -> mock(DeptApi.class));
            context.register(Config.class, BpmModelController.class);
            context.refresh();
            var api = context.getBean(BpmModelController.class);
            assertThrows(AccessDeniedException.class, () -> api.getModelList(null));
            assertThrows(AccessDeniedException.class, () -> api.getSimpleModel("1"));
            when(security.hasPermission("bpm:model:query")).thenReturn(true);
            assertThrows(AccessDeniedException.class, () -> api.updateModelSortBatch(List.of("1")));
            verifyNoInteractions(models);
            when(security.hasPermission("bpm:model:update")).thenReturn(true);
            assertTrue(api.updateModelSortBatch(List.of("1")).getData());
        }
    }
}
