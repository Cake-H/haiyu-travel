package cn.iocoder.yudao.module.haiyu.framework;

import cn.iocoder.yudao.module.haiyu.dal.mysql.report.StoreBusinessDay;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.util.DocTrees;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePathScanner;
import org.junit.jupiter.api.Test;

import java.beans.Introspector;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 按文件收紧存量预算。新文件的直接数据库访问预算默认为零。 */
class ArchitectureTest {

    private static final Pattern DIRECT = Pattern.compile(
            "(?<![.\\w])jdbc\\s*\\.|\\b(?:NamedParameterJdbcTemplate|JdbcTemplate|JdbcOperations|JdbcClient|DriverManager|PreparedStatement|Statement|Connection|ResultSet)\\b");
    private static final Pattern EXTERNAL_VO = Pattern.compile(
            "cn\\.iocoder\\.yudao\\.module\\.(?!haiyu\\.)\\w+\\.controller\\.[\\w.]*VO\\b");
    private static final Pattern BYPASS = Pattern.compile(
            "@TenantIgnore|@InterceptorIgnore|@DataPermission\\s*\\(\\s*enable\\s*=\\s*false|TenantUtils\\.executeIgnore");

    /** 旧调用逐一绑定到类、方法及调用内容，删除一处不能为另一处腾出额度。 */
    @Test
    void requireDocumentedServicesAndApprovedLegacyCalls() throws IOException {
        Path base = Path.of("..").toAbsolutePath().normalize();
        Properties allowance = new Properties();
        try (InputStream in = getClass().getResourceAsStream("/phase02/legacy-calls.properties")) {
            assertNotNull(in);
            allowance.load(in);
        }

        List<Path> sources = new java.util.ArrayList<>();
        for (String module : List.of("yudao-module-haiyu", "yudao-module-haiyu-mini")) {
            try (var files = Files.walk(base.resolve(module).resolve("src"))) {
                files.filter(path -> path.toString().endsWith(".java")).forEach(sources::add);
            }
        }
        var compiler = javax.tools.ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler, "架构检查必须在 JDK 下执行");
        try (var manager = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            var task = (JavacTask) compiler.getTask(null, manager, null, List.of("-proc:none"),
                    null, manager.getJavaFileObjectsFromPaths(sources));
            var docs = DocTrees.instance(task);
            for (var unit : task.parse()) {
                String path = base.relativize(Path.of(unit.getSourceFile().toUri())).toString().replace('\\', '/');
                if (!path.contains("/src/main/java/")) {
                    continue;
                }
                boolean service = path.contains("/service/");
                if (path.contains("/dal/")) {
                    assertFalse(unit.getSourceFile().getCharContent(true).toString()
                            .contains("import cn.iocoder.yudao.module.haiyu.service."), path);
                }
                boolean controller = path.endsWith("Controller.java");
                if (path.startsWith("yudao-module-haiyu-mini/")) {
                    String source = unit.getSourceFile().getCharContent(true).toString();
                    assertFalse(source.contains("module.haiyu.dal.mysql."), path);
                }
                new TreePathScanner<Void, Void>() {
                    @Override
                    public Void visitMethod(MethodTree method, Void unused) {
                        boolean route = controller && method.getModifiers().getAnnotations().stream()
                                .anyMatch(a -> a.getAnnotationType().toString().endsWith("Mapping"));
                        if (method.getReturnType() != null && (service || route)) {
                            var doc = docs.getDocCommentTree(getCurrentPath());
                            assertTrue(doc != null && !doc.getFullBody().isEmpty(), path + "#" + method.getName());
                        }
                        if (route) {
                            assertTrue(method.getModifiers().getAnnotations().stream()
                                    .anyMatch(a -> a.getAnnotationType().toString().endsWith("Operation")), path);
                        }
                        return super.visitMethod(method, unused);
                    }

                    @Override
                    public Void visitMethodInvocation(MethodInvocationTree call, Void unused) {
                        if (call.getMethodSelect() instanceof MemberSelectTree select
                                && select.getExpression().toString().equals("jdbc")) {
                            var parent = getCurrentPath().getParentPath();
                            while (parent != null && !(parent.getLeaf() instanceof MethodTree)) {
                                parent = parent.getParentPath();
                            }
                            assertNotNull(parent, path);
                            var method = (MethodTree) parent.getLeaf();
                            String key = path + ":" + method.getName() + ":" + fingerprint(call.toString());
                            int count = Integer.parseInt(allowance.getProperty(key, "0"));
                            assertTrue(count > 0, "未登记的直接访问 " + key);
                            if (count == 1) {
                                allowance.remove(key);
                            } else {
                                allowance.setProperty(key, String.valueOf(count - 1));
                            }
                        }
                        return super.visitMethodInvocation(call, unused);
                    }
                }.scan(unit, null);
            }
        }
        assertTrue(allowance.isEmpty(), () -> "应删除已迁移的方法登记 " + allowance.keySet());
    }

    private static String fingerprint(String call) {
        return cn.hutool.crypto.digest.DigestUtil.sha256Hex(call);
    }

    @Test
    void enforceBoundariesAndRemainingJdbcBudget() throws IOException {
        Properties limits = new Properties();
        try (InputStream resource = getClass().getResourceAsStream("/phase02/legacy.properties")) {
            assertNotNull(resource);
            limits.load(resource);
        }
        Path root = Path.of("..").toAbsolutePath().normalize();
        for (String module : List.of("yudao-module-haiyu", "yudao-module-haiyu-mini")) {
            Path sources = root.resolve(module).resolve("src");
            assertTrue(Files.isDirectory(sources));
            try (var paths = Files.walk(sources)) {
                for (Path path : paths.filter(file -> file.toString().endsWith(".java")).toList()) {
                    String file = root.relativize(path).toString().replace('\\', '/');
                    if (file.endsWith("/framework/ArchitectureTest.java")) {
                        continue;
                    }
                    String source = Files.readString(path);
                    assertFalse(EXTERNAL_VO.matcher(source).find(), file);
                if (file.contains("/src/main/")) {
                    assertFalse(source.contains("import cn.iocoder.yudao.module.member.service.")
                            || source.contains("import cn.iocoder.yudao.module.system.service.tenant.")
                            || source.contains("import cn.iocoder.yudao.module.system.service.social.SocialClientService;"),
                            file);
                    assertFalse(source.contains("@Transactional(propagation = Propagation.MANDATORY)"), file);
                }
                    if (module.endsWith("-mini") && file.contains("/src/main/java/") && file.contains("/service/")) {
                        assertTrue(file.contains("/service/mini/"), file);
                    }
                    if (file.contains("/src/main/") && file.contains("/service/mini/finance/")) {
                        assertFalse(source.contains("module.pay.service.") || source.contains("module.pay.dal.")
                                || source.contains("module.pay.framework.")
                                || Pattern.compile("module\\.haiyu\\.service\\.(?!mini\\.)").matcher(source).find(), file);
                    }
                    if (file.contains("/src/main/") && file.contains("/service/finance/")) {
                        assertFalse(source.contains("RentalCatalog.require") || source.contains("invalidParamException"), file);
                    }
                    long budget = Long.parseLong(limits.getProperty(file, "0"));
                    if (file.contains("/src/test/")) {
                        assertEquals(0, budget, file);
                        assertFalse(source.contains(".getConnection(") || source.contains(".prepareStatement("), file);
                    }
                    assertTrue(DIRECT.matcher(source).results().count() <= budget, file);
                    if (file.endsWith("Controller.java")) {
                        assertFalse(source.contains(".dal.mysql.") || source.contains("JdbcTemplate"), file);
                        assertFalse(source.contains("new ObjectMapper(")
                                || source.contains("new com.fasterxml.jackson.databind.ObjectMapper("), file);
                        if (module.endsWith("-mini")) {
                            assertFalse(source.contains("import cn.iocoder.yudao.module.promotion.api."), file);
                        }
                    }
                    if (file.endsWith("Mapper.java") && file.contains("/src/main/")) {
                        assertFalse(source.contains("throw new IllegalStateException("), file);
                    }
                    if (file.contains("/src/main/") && !file.endsWith("TenantSmsClientFactory.java")) {
                        assertFalse(source.contains("new TencentSmsClient(") || source.contains("new AliyunSmsClient("), file);
                    }
                    long allowed = file.endsWith("/platform/PlatformOverviewServiceImpl.java") ? 1 : 0;
                    assertTrue(BYPASS.matcher(source).results().count() <= allowed, file);
                }
            }
        }
        // 严禁上游报表模块反向引用海域专属配置键
        Path reportMain = root.resolve("yudao-module-report").resolve("src/main/java");
        if (Files.isDirectory(reportMain)) {
            try (var paths = Files.walk(reportMain)) {
                for (Path path : paths.filter(p -> p.toString().endsWith(".java")).toList()) {
                    assertFalse(Files.readString(path).contains("haiyu.platform."), path.toString());
                }
            }
        }
    }

    @Test
    void mapperNamesCannotShadowNativeResourceInjection() throws IOException {
        Path root = Path.of("..").toAbsolutePath().normalize();
        Set<String> names = new HashSet<>();
        for (String module : List.of("yudao-module-haiyu", "yudao-module-haiyu-mini")) {
            try (var paths = Files.walk(root.resolve(module).resolve("src/main/java"))) {
                for (Path mapper : paths.filter(p -> p.toString().endsWith("Mapper.java")).toList()) {
                    String type = mapper.getFileName().toString().replace(".java", "");
                    assertTrue(names.add(Introspector.decapitalize(type)), type);
                }
            }
        }
        // 原生 @Resource 默认按字段名优先注入，Mapper 接口类型不同仍可能抢占名称。
        Pattern field = Pattern.compile("@Resource\\s+private\\s+[\\w.]+\\s+(\\w+)\\s*;");
        for (String module : List.of("pay", "member", "system", "infra")) {
            Path sources = root.resolve("yudao-module-" + module).resolve("src/main/java");
            try (var paths = Files.walk(sources)) {
                for (Path path : paths.filter(p -> p.toString().endsWith(".java")).toList()) {
                    var matcher = field.matcher(Files.readString(path));
                    while (matcher.find()) {
                        assertFalse(names.contains(matcher.group(1)), path + " " + matcher.group(1));
                    }
                }
            }
        }
    }

    @Test
    void daylightSavingUsesCalendarMidnight() {
        ZoneId zone = ZoneId.of("America/New_York");
        StoreBusinessDay spring = StoreBusinessDay.of(LocalDate.of(2026, 3, 8), zone);
        StoreBusinessDay autumn = StoreBusinessDay.of(LocalDate.of(2026, 11, 1), zone);
        assertEquals(23, Duration.between(spring.start(), spring.end()).toHours());
        assertEquals(25, Duration.between(autumn.start(), autumn.end()).toHours());
    }

    @Test
    void menuCapabilitiesAreStableAcrossDatabaseIds() {
        assertEquals("trade", CommerceAccessConfiguration.capabilityOf("/rental/booking"));
        assertEquals("kefu", CommerceAccessConfiguration.capabilityOf("/promotion/kefu-message"));
        assertEquals("promotion", CommerceAccessConfiguration.capabilityOf("/promotion/coupon"));
        assertEquals("/member", CommerceAccessConfiguration.capabilityOf("/member/user"));
    }

    /** 关键写表只允许责任域 Mapper 修改，检查写语句的首个目标表。 */
    @Test
    void enforceOrderContractAndRefundOwnership() throws IOException {
        Path root = Path.of("src/main/resources/mapper");
        var owners = java.util.Map.of("rent_rental_order", "rental", "rent_order_change", "rental",
                "rent_contract", "fulfillment", "fin_refund", "finance", "fin_deposit", "finance",
                "fin_deposit_action", "finance");
        var writes = Pattern.compile("(?i)\\b(?:update|insert\\s+into|delete\\s+from)\\s+(\\w+)");
        try (var files = Files.walk(root)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".xml")).toList()) {
                String domain = root.relativize(file).getName(0).toString();
                var matcher = writes.matcher(Files.readString(file).replace("`", ""));
                while (matcher.find()) {
                    String table = matcher.group(1).toLowerCase(java.util.Locale.ROOT);
                    if (table.startsWith("fin_")) {
                        assertEquals("finance", domain, file + " 写入 " + table);
                    }
                    if (owners.containsKey(table)) {
                        assertEquals(owners.get(table), domain, file + " 写入 " + table);
                    }
                }
            }
        }
    }

    /** 渠道、履约、财务和租赁服务不得直接使用其他领域的业务 Mapper。 */
    @Test
    void rejectForeignMappersInOrderServices() throws IOException {
        Path root = Path.of("src/main/java/cn/iocoder/yudao/module/haiyu/service");
        var mapper = Pattern.compile("haiyu\\.dal\\.mysql\\.(rental|fulfillment|finance|integration)\\.");
        for (String domain : List.of("rental", "fulfillment", "finance", "integration")) {
            try (var files = Files.walk(root.resolve(domain))) {
                for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                    var matcher = mapper.matcher(Files.readString(file));
                    while (matcher.find()) {
                        assertEquals(domain, matcher.group(1), file.toString());
                    }
                }
            }
        }
    }
}
