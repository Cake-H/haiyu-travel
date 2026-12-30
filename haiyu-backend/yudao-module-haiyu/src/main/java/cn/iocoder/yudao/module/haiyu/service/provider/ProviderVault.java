package cn.iocoder.yudao.module.haiyu.service.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.integration.ProviderCredentialDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.integration.ProviderCredentialMapper;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;

/** 管理企业服务凭据的版本和密文。 */
@Service
public class ProviderVault {

    private final ProviderCredentialMapper versions;
    private final ObjectMapper mapper;
    private final String keyFile;
    private final SecureRandom random = new SecureRandom();

    public ProviderVault(ProviderCredentialMapper versions, ObjectMapper mapper, @Value("${haiyu.provider.key-file:}") String keyFile) {
        this.versions = versions;
        this.mapper = mapper;
        this.keyFile = keyFile;
    }

    /** 保存新版本密文并更新账号指针。 */
    public void rotate(long tenant, long account, long operator, ProviderCredentials credentials) {
        // 调用方在同一事务内先锁定账号行，串行分配版本。
        checkTenant(tenant);
        Integer version = versions.nextVersion(tenant, account);
        byte[] nonce = new byte[12];
        random.nextBytes(nonce);
        byte[] ciphertext;
        try {
            ciphertext = cipher(Cipher.ENCRYPT_MODE, tenant, account, version, nonce).doFinal(mapper.writeValueAsBytes(credentials));
        } catch (Exception ex) {
            throw new IllegalStateException("无法使用本地凭据加密主密钥");
        }
        if (ciphertext.length > 8192) {
            throw new IllegalArgumentException("凭据过长");
        }
        ProviderCredentialDO row = new ProviderCredentialDO();
        row.setTenantId(tenant);
        row.setAccountId(account);
        row.setVersionNo(version);
        row.setNonce(nonce);
        row.setCiphertext(ciphertext);
        row.setOperatorId(operator);
        if (versions.insert(row) != 1 || versions.pointToVersion(tenant, account, "local:v" + version) != 1) {
            throw new IllegalStateException("凭据版本切换失败");
        }
    }

    /** 核对调用上下文与凭据所属企业。 */
    private void checkTenant(long tenant) {
        if (TenantContextHolder.isIgnore() || TenantContextHolder.getRequiredTenantId() != tenant) {
            throw new IllegalStateException("凭据租户不匹配");
        }
    }

    /** 按账号和版本读取凭据，避免轮换后将历史请求误配到新版本。 */
    public ProviderCredentials load(long tenant, long account, String reference) {
        if (reference == null) {
            return null;
        }
        if (!reference.matches("local:v[1-9][0-9]{0,8}")) {
            throw new IllegalStateException("未知凭据引用");
        }
        int version = Integer.parseInt(reference.substring(7));
        checkTenant(tenant);
        ProviderCredentialDO row = versions.selectVersion(tenant, account, version);
        if (row == null) {
            throw new IllegalStateException("绑定凭据版本不存在");
        }
        byte[] data = null;
        try {
            data = cipher(Cipher.DECRYPT_MODE, tenant, account, version, row.getNonce()).doFinal(row.getCiphertext());
            return mapper.readValue(data, ProviderCredentials.class);
        } catch (Exception ex) {
            throw new IllegalStateException("绑定凭据校验失败");
        } finally {
            if (data != null) {
                java.util.Arrays.fill(data, (byte) 0);
            }
        }
    }

    /** 使用企业、账号与版本作为认证数据初始化加密器。 */
    private Cipher cipher(int mode, long tenant, long account, int version, byte[] nonce) throws Exception {
        if (keyFile.isBlank()) {
            throw new IllegalStateException("凭据主密钥未配置");
        }
        byte[] key = Files.readAllBytes(Path.of(keyFile));
        if (key.length != 32) {
            throw new IllegalStateException("凭据主密钥长度错误");
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        try {
            cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        } finally {
            java.util.Arrays.fill(key, (byte) 0);
        }

        // 将密文绑定到企业、账号和版本，防止跨记录替换。
        cipher.updateAAD((tenant + ":" + account + ":" + version).getBytes(StandardCharsets.US_ASCII));
        return cipher;
    }
}
