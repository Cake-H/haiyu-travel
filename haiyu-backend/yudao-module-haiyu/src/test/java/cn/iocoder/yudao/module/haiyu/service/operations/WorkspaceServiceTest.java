package cn.iocoder.yudao.module.haiyu.service.operations;

import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.controller.admin.operations.vo.WorkspaceRespVO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.store.StoreDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.operations.WorkspaceMapper;
import cn.iocoder.yudao.module.haiyu.service.store.StoreService;
import cn.iocoder.yudao.module.haiyu.support.MapperFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WorkspaceServiceTest {
    private final StoreService stores = mock(StoreService.class);
    private final SecurityFrameworkService security = mock(SecurityFrameworkService.class);
    private final EmbeddedDatabase db = new EmbeddedDatabaseBuilder()
            .setType(EmbeddedDatabaseType.H2)
            .setName(UUID.randomUUID() + ";MODE=MySQL;TIME ZONE=UTC")
            .build();
    private WorkspaceService service;
    private final LocalDate day = LocalDate.now(ZoneOffset.UTC);

    @BeforeEach
    void setup() throws Exception {
        WorkspaceMapper mapper = MapperFixture.session(db).getMapper(WorkspaceMapper.class);
        service = new WorkspaceServiceImpl(stores, security, mapper);
        TenantContextHolder.setTenantId(10L);
        StoreDO store = new StoreDO();
        store.setId(1L);
        store.setTimeZone("UTC");
        store.setStoreName("A");
        store.setStatus(1);
        when(stores.getWorkspaceStores()).thenReturn(List.of(store));
    }

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
        db.shutdown();
    }

    @Test
    void noPermissionsSkipsAllBusinessTables() {
        assertEquals(new WorkspaceRespVO.Branch("A", true, day.toString(), null, null, null, null, null, null),
                service.overview().branches().get(0));
    }

    @Test
    void tenantStoreDeletionAndLocalDayBoundaries() {
        when(security.hasPermission("haiyu:operations:order")).thenReturn(true);
        when(security.hasPermission("haiyu:operations:ticket-summary")).thenReturn(true);
        load("orders");
        assertEquals(new WorkspaceRespVO.Branch("A", true, day.toString(), null, 3L, 1L, 1L, null, 3L),
                service.overview().branches().get(0));
    }

    @Test
    void rentableNeedsStockAndEffectivePriceAndCountsEachCarOnce() {
        when(security.hasPermission("haiyu:operations:fleet")).thenReturn(true);
        load("fleet");
        var limited = service.overview().branches().get(0);
        assertNull(limited.available());
        assertEquals(1L, limited.preparation());
        when(security.hasPermission("haiyu:operations:stock")).thenReturn(true);
        load("stock");
        assertEquals(0L, service.overview().branches().get(0).available());
        load("price");
        assertEquals(1L, service.overview().branches().get(0).available());
        load("offline");
        assertEquals(0L, service.overview().branches().get(0).available());
    }

    private void load(String name) {
        new ResourceDatabasePopulator(new ClassPathResource("phase02/" + name + ".sql")).execute(db);
    }
}
