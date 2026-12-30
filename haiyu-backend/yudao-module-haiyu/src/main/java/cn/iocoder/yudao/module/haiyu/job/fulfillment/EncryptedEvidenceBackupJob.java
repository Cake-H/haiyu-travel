package cn.iocoder.yudao.module.haiyu.job.fulfillment;

import cn.iocoder.yudao.framework.quartz.core.handler.JobHandler;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.job.TenantJob;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateFileApi;
import cn.iocoder.yudao.module.haiyu.api.integration.DispatchLeaseApi;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Provider;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

/** 仅复制已归档的私有密文，临时上传不出本机。备份失败不改变主文件的读取权限；从 mini 收口回核心履约域任务目录。 */
@Component("haiyuEncryptedBackupJob")
@Slf4j
public class EncryptedEvidenceBackupJob implements JobHandler {
    // LOCAL_GCM 文件布局为 12 字节随机数、密文和 16 字节认证标签。
    private static final int ENVELOPE_BYTES = 12 + 16;

    private final TenantFrameworkService tenants;
    private final ProviderRuntime runtime;
    private final PrivateFileApi metadata;
    private final DispatchLeaseApi leases;
    private final String directory;
    @Value("${haiyu.scheduling.local-fallback-enabled:true}")
    private boolean localFallbackEnabled = true;

    public EncryptedEvidenceBackupJob(
            TenantFrameworkService tenants,
            ProviderRuntime runtime,
            PrivateFileApi metadata,
            DispatchLeaseApi leases,
            @Value("${haiyu.mini.evidence-dir:}") String directory) {
        this.tenants = tenants;
        this.runtime = runtime;
        this.metadata = metadata;
        this.leases = leases;
        this.directory = directory;
    }

    /** 芋道 Quartz 集群调度入口，备份当前租户已归档的加密私有凭证。 */
    @Override
    @TenantJob
    public String execute(String param) {
        if (directory.isBlank()) {
            return "skipped:empty-dir";
        }
        long tenant = TenantContextHolder.getRequiredTenantId();
        copy(tenant);
        return "tenant=" + tenant;
    }

    /** 逐租户领取已归档凭证，单个企业失败不影响其他企业。 */
    @Scheduled(fixedDelay = 120000, initialDelay = 120000)
    public void backup() {
        if (!localFallbackEnabled || directory.isBlank()) {
            return;
        }
        for (long tenant : tenants.getTenantIdList()) {
            try {
                TenantUtils.execute(tenant, () -> copy(tenant));
            } catch (RuntimeException ex) {
                log.warn("企业 {} 私有文件备份未完成", tenant, ex);
            }
        }
    }

    /** 每个备份任务独立领取，远端核对成功后才确认本次领取完成。 */
    private void copy(long tenant) {
        var route = runtime.find("STORAGE");
        if (route.isEmpty()) {
            return;
        }

        for (var file : metadata.pendingBackups(route.get().id())) {
            try {
                int attempt = leases.claimBackup(route.get().id(), file.id());
                if (attempt > 0) {
                    upload(tenant, route.get(), file);
                    leases.finishBackup(route.get().id(), file.id(), attempt);
                }
            } catch (RuntimeException | IOException ex) {
                log.warn("租户 {} 凭证 {} 备份未确认", tenant, file.id(), ex);
            }
        }
    }

    /** 校验本地路径和归档大小，再按固定账号上传并核实对象长度。 */
    private void upload(long tenant, ProviderRuntime.Route route, PrivateFileApi.Backup file) throws IOException {
        String key = file.objectKey();
        Path base = Path.of(directory).toRealPath();
        Path root = base.resolve(Long.toString(tenant));
        Path path = base.resolve(key).normalize();
        if (!key.startsWith(tenant + "/") || !path.startsWith(root)
                || !path.toRealPath().startsWith(root) || !Files.isRegularFile(path)) {
            throw new IOException("凭证路径异常");
        }

        if (file.plainBytes() == null || file.plainBytes() <= 0
                || Files.size(path) - ENVELOPE_BYTES != file.plainBytes()) {
            throw new IOException("本地凭证长度与归档记录不符");
        }

        var access = runtime.use("STORAGE");
        if (!access.route().equals(route)) {
            throw new IllegalStateException("备份渠道版本已变更");
        }

        String bucket = access.data().field("bucket");
        try (S3Client client = openClient(access)) {
            PutObjectRequest request = PutObjectRequest.builder().bucket(bucket).key(key)
                    .contentType("application/octet-stream").build();
            client.putObject(request, RequestBody.fromFile(path));

            var stored = client.headObject(HeadObjectRequest.builder().bucket(bucket).key(key).build());
            if (stored.contentLength() == null || stored.contentLength() - ENVELOPE_BYTES != file.plainBytes()) {
                throw new IOException("远端凭证长度不符");
            }
        }
    }

    /** 仅从受支持的厂商和地域构造地址，不接收外部传入的完整 URL。 */
    S3Client openClient(ProviderRuntime.Access access) {
        var credentials = access.data();
        String region = credentials.field("region");
        String host = access.route().provider() == Provider.ALIYUN
                ? "oss-" + region + ".aliyuncs.com" : "cos." + region + ".myqcloud.com";
        var key = AwsBasicCredentials.create(credentials.apiKey(), credentials.apiSecret());
        return S3Client.builder().endpointOverride(URI.create("https://" + host))
                .region(Region.of(region)).credentialsProvider(StaticCredentialsProvider.create(key))
                .overrideConfiguration(config -> config.apiCallTimeout(Duration.ofSeconds(20))).build();
    }
}
