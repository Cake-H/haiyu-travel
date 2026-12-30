package cn.iocoder.yudao.module.haiyu.service.fulfillment;

import cn.hutool.crypto.digest.DigestUtil;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateFileApi;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.fulfillment.PrivateFileDO;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.fulfillment.PrivateFileLinkDO;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.PrivateFileLinkMapper;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.PrivateFileMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

/** 维护私有附件的归属、关联关系与备份清单。 */
@Service
@RequiredArgsConstructor
public class PrivateFileServiceImpl implements PrivateFileApi {

    private static final String PROVIDER = "LOCAL_GCM";
    private static final String BUCKET = "mini-private";

    private final PrivateFileMapper files;
    private final PrivateFileLinkMapper links;

    /** 仅选择可归档的密文，按目标账号区分备份进度。 */
    @Override
    public List<Backup> pendingBackups(long account) {
        return files.selectPendingBackups(tenant(), account).stream()
                .map(row -> new Backup(row.getId(), row.getObjectKey(), row.getFileSizeByte())).toList();
    }

    /** 校验员工是否可向指定门店任务上传凭证。 */
    @Override
    public boolean canUpload(long store, long task, long staff) {
        return files.hasTask(tenant(), store, task, staff);
    }

    /** 保存密文定位信息和原始内容摘要，不保存明文文件。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public long save(long tenant, String object, String type, byte[] digest, long bytes) {
        if (tenant != tenant() || !object.startsWith(tenant + "/")) {
            throw exception(FORBIDDEN);
        }
        PrivateFileDO row = new PrivateFileDO();
        row.setTenantId(tenant);
        row.setBucketName(BUCKET);
        row.setObjectKey(object);
        row.setObjectDigest(DigestUtil.sha256(PROVIDER + ":" + BUCKET + ":" + object));
        row.setProviderCode(PROVIDER);
        row.setContentDigest(digest);
        row.setContentType(type);
        row.setFileSizeByte(bytes);
        row.setSecurityLevel(4);
        row.setStatus(2);
        if (!"application/pdf".equals(type) && !"text/csv".equals(type)) {
            row.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusDays(1));
        }
        if (files.insert(row) != 1 || row.getId() == null) {
            throw invalidParamException("凭证保存失败");
        }
        return row.getId();
    }

    /** 将凭证与订单、任务或其他业务实体建立关联。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void link(long file, String entity, long target, String purpose, int slot) {
        PrivateFileLinkDO link = new PrivateFileLinkDO();
        link.setTenantId(tenant());
        link.setFileId(file);
        link.setEntityType(entity);
        link.setEntityId(target);
        link.setPurposeCode(purpose);
        link.setSortNo(slot);
        if (links.insert(link) != 1) {
            throw invalidParamException("凭证关联失败");
        }
    }

    /** 只允许上传者将本企业临时文件转为业务附件。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void attach(long tenant, long member, long file, String entity, long target, String purpose) {
        if (tenant != tenant() || !Objects.equals(SecurityFrameworkUtils.getLoginUserId(), member)
                || links.attach(tenant, member, file, entity, target, purpose) != 2) {
            throw invalidParamException("附件已失效、已使用或无权关联");
        }
    }

    /** 按租户、用途及文件类型解析私有对象键。 */
    @Override
    public String objectKey(long tenant, long file, String type) {
        if (tenant != tenant()) {
            throw exception(FORBIDDEN);
        }
        var row = files.selectOne(new LambdaQueryWrapperX<PrivateFileDO>()
                .select(PrivateFileDO::getObjectKey)
                .eq(PrivateFileDO::getTenantId, tenant).eq(PrivateFileDO::getId, file)
                .eq(PrivateFileDO::getBucketName, BUCKET).eq(PrivateFileDO::getProviderCode, PROVIDER)
                .eq(PrivateFileDO::getContentType, type).eq(PrivateFileDO::getStatus, 2)
                .ge("application/pdf".equals(type) || "text/csv".equals(type), PrivateFileDO::getSecurityLevel, 3)
                .isNull(PrivateFileDO::getExpiresAt));
        if (row == null) {
            throw invalidParamException("文件暂不可用");
        }
        return row.getObjectKey();
    }

    /** 按订单关系定位文件，客户端不得直接指定存储路径。 */
    @Override
    public long orderFile(long tenant, long order, long customer, String type, String receipt, int side) {
        if (tenant != tenant()) {
            throw exception(FORBIDDEN);
        }
        List<Long> ids = files.selectOrderFiles(tenant, order, customer, type, receipt, side);
        if (ids.size() != 1 || ids.get(0) == null) {
            throw invalidParamException("未找到归档凭证");
        }
        return ids.get(0);
    }

    /** 防止从未授权的租户上下文访问私有附件。 */
    private long tenant() {
        var user = SecurityFrameworkUtils.getLoginUser();
        Long tenant = TenantContextHolder.getTenantId();
        if (tenant == null || TenantContextHolder.isIgnore() || (user != null
                && (!tenant.equals(user.getTenantId()) || user.getVisitTenantId() != null))) {
            throw exception(FORBIDDEN);
        }
        return tenant;
    }

    /** 公开媒体与私有凭证分开查询，按在售车型归属门店。 */
    @Override
    public List<PublicMedia> publicMedia(long store, long vehicle) {
        return files.selectPublicMedia(tenant(), store, vehicle);
    }

    /** 内容重复、位置错配或文件过期时回滚整组交接凭证。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void retainHandover(long task, long staff, List<Long> ids) {
        long tenant = tenant();
        String prefix = tenant + "/handover/" + task + "/" + staff + "/";
        var digests = new java.util.HashSet<String>();
        for (int slot = 0; slot < ids.size(); slot++) {
            long file = ids.get(slot);
            var hashes = files.lockHandoverDigest(tenant, file, prefix, task, slot);
            if (hashes.size() != 1 || hashes.get(0) == null || !digests.add(hashes.get(0))
                    || files.retainHandover(tenant, file) != 1) {
                throw invalidParamException("请为每个位置分别上传有效凭证");
            }
        }
    }
}
