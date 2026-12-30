package cn.iocoder.yudao.module.haiyu.service.fulfillment;

import cn.hutool.crypto.digest.DigestUtil;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateEvidenceApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateFileApi;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 单机联调私有证据存储。目录必须位于静态服务之外，仅保存密文。 */
@Slf4j
@Service
public class PrivateEvidenceServiceImpl implements PrivateEvidenceApi {

    private static final int LIMIT = 4 * 1024 * 1024;
    private final String root;
    private final String key;
    private final PrivateFileApi metadata;
    private final CustomerAccessApi access;
    private final SecureRandom random = new SecureRandom();

    public PrivateEvidenceServiceImpl(PrivateFileApi metadata, CustomerAccessApi access,
            @Value("${haiyu.mini.evidence-dir:}") String root, @Value("${haiyu.mini.evidence-key:}") String key) {
        this.root = root;
        this.key = key;
        this.metadata = metadata;
        this.access = access;
    }

    /** 按当前门店和任务权限保存交接照片。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public long upload(long store, long task, int slot, MultipartFile image) throws IOException {
        require(!root.isBlank() && !key.isBlank(), "尚未配置私有凭证存储");
        long staff = access.requireStaff(store).id();
        long tenant = TenantContextHolder.getRequiredTenantId();
        require(metadata.canUpload(store, task, staff), "未接单或无权上传");
        return save(tenant, "handover/" + task, staff, "RENT_TASK", task, "HANDOVER", slot, image);
    }

    /** 暂存文件尚未关联业务记录，不能仅凭文件编号开放读取。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public long stage(MultipartFile image) throws IOException {
        var account = access.account();
        require(!root.isBlank() && !key.isBlank(), "尚未配置私有凭证存储");
        return save(account.tenant(), "stage", account.member(), "MINI_MEMBER", account.member(), "PENDING", 0, image);
    }

    /** 建立凭证与业务记录的关联，后续下载按关联关系授权。 */
    @Override
    public void attach(long tenant, long member, long file, String entity, long target, String purpose) {
        metadata.attach(tenant, member, file, entity, target, purpose);
    }

    /** 验证图片大小、格式和像素数量后绑定业务记录。 */
    private long save(long tenant, String folder, long staff, String entity, long task,
                      String purpose, int slot, MultipartFile image) throws IOException {
        require(!image.isEmpty() && image.getSize() <= LIMIT, "单张照片不能超过 4 MB");
        try (var stream = new MemoryCacheImageInputStream(image.getInputStream())) {
            var readers = ImageIO.getImageReaders(stream);
            require(readers.hasNext(), "无法识别图片");
            var reader = readers.next();
            try {
                reader.setInput(stream);
                require("JPEG".equalsIgnoreCase(reader.getFormatName())
                        && (long) reader.getWidth(0) * reader.getHeight(0) <= 24000000L && reader.read(0) != null,
                        "请上传有效 JPEG 照片");
            } finally {
                reader.dispose();
            }
        }
        long id = persist(tenant, folder, staff, image.getBytes(), "image/jpeg");
        metadata.link(id, entity, task, purpose, slot);
        return id;
    }

    /** 渠道适配器验签后在归档事务中保存 PDF，不开放客户端上传。 */
    @Override
    public long archive(long tenant, String request, long customer, byte[] pdf) throws IOException {
        require(pdf != null && pdf.length > 5 && pdf.length <= 4 * LIMIT
                && "%PDF-".equals(new String(pdf, 0, 5, StandardCharsets.US_ASCII)), "归档文件不是有效 PDF");
        long file = persist(tenant, "archive/" + UUID.fromString(request), customer, pdf, "application/pdf");
        metadata.objectKey(tenant, file, "application/pdf");
        return file;
    }

    /** 将密文写入租户私有目录，数据库事务回滚时清理本次写入。 */
    private long persist(long tenant, String folder, long staff, byte[] data, String type) throws IOException {
        require(!root.isBlank() && !key.isBlank(), "尚未配置私有凭证存储");
        String object = tenant + "/" + folder + "/" + staff + "/" + UUID.randomUUID();
        require(TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive(), "凭证写入需要事务");
        require(!TenantContextHolder.isIgnore() && TenantContextHolder.getRequiredTenantId() == tenant,
                "凭证租户不匹配");
        Path base = Files.createDirectories(Path.of(root)).toRealPath();
        Path path = base.resolve(object).normalize();
        require(path.startsWith(base), "归档路径异常");
        Files.createDirectories(path.getParent());
        require(path.getParent().toRealPath().startsWith(base.resolve(Long.toString(tenant))), "归档目录异常");
        byte[] nonce = new byte[12];
        random.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            byte[] secret = Base64.getDecoder().decode(key);
            require(secret.length == 32, "凭证密钥须为 32 字节");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(secret, "AES"), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(object.getBytes(StandardCharsets.US_ASCII));
            byte[] encrypted = cipher.doFinal(data);
            Files.write(path, ByteBuffer.allocate(nonce.length + encrypted.length).put(nonce).put(encrypted).array(),
                    StandardOpenOption.CREATE_NEW);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("凭证加密失败", ex);
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {

            /** 仅在原业务事务回滚后清除未归档密文。 */
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ex) {
                        throw new IllegalStateException("需清理未关联的加密凭证", ex);
                    }
                }
            }
        });
        return metadata.save(tenant, object, type, DigestUtil.sha256(data), data.length);
    }

    /** 复核文件路径、类型和认证标签后返回解密内容并记录访问。 */
    @Override
    public byte[] read(long tenant, long file, String type) throws IOException {
        require(!root.isBlank() && !key.isBlank(), "文件暂不可用");
        String object = metadata.objectKey(tenant, file, type);
        Path base = Path.of(root).toRealPath();
        Path tenantRoot = base.resolve(Long.toString(tenant));
        Path path = base.resolve(object).normalize();
        require(object.startsWith(tenant + "/") && path.startsWith(tenantRoot)
                && path.toRealPath().startsWith(tenantRoot) && Files.isRegularFile(path)
                && Files.size(path) <= 4L * LIMIT + 28 && Files.size(path) >= 28, "归档路径或大小异常");
        byte[] data = Files.readAllBytes(path);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(Base64.getDecoder().decode(key), "AES"),
                    new GCMParameterSpec(128, data, 0, 12));
            cipher.updateAAD(object.getBytes(StandardCharsets.US_ASCII));
            byte[] result = cipher.doFinal(data, 12, data.length - 12);
            log.info("租户 {} 访问私有凭证 {}，操作人 {}", tenant, file, SecurityFrameworkUtils.getLoginUserId());
            return result;
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("凭证校验失败", ex);
        }
    }

    /** 复用现有私有目录、密文和回滚清理机制，凭证归属由对账批次登记。 */
    @Override
    public long archiveStatement(long tenant, long operator, byte[] content) throws IOException {
        require(content != null && content.length > 0 && content.length <= LIMIT, "账单大小无效");
        return persist(tenant, "statement", operator, content, "text/csv");
    }
}
