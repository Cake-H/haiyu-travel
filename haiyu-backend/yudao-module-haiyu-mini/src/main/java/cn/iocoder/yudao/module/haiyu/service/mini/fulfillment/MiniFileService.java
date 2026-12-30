package cn.iocoder.yudao.module.haiyu.service.mini.fulfillment;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateEvidenceApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateFileApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 按订单及作业权限解析并读取私有凭证。 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class MiniFileService {

    private final PrivateFileApi metadata;
    private final CustomerAccessApi access;
    private final RentalOrderQueryApi orders;
    private final PrivateEvidenceApi files;

    public record Selection(String number, Long store, String type, String receipt, int side) {
    }

    /** 从订单关系解析文件标识，下载调用方不能直接传入磁盘路径。 */
    public long resolve(Selection selection) {
        var order = orders.lock(selection.store(), selection.number());
        require(!"INVOICE".equals(selection.type()) || selection.store() == null, "发票仅供本人查阅");
        return metadata.orderFile(order.tenant(), order.id(), order.customer(), selection.type(),
                selection.receipt(), selection.side());
    }

    /** 依照当前订单归属下载文件，凭证兑换还需核对授权时的文件编号。 */
    public byte[] download(
            String number,
            Long store,
            String type,
            String receipt,
            int side) throws java.io.IOException {
        return download(new Selection(number, store, type, receipt, side), null);
    }

    /** 依照当前订单归属下载文件，凭证兑换还需核对授权时的文件编号。 */
    public byte[] download(Selection selection, Long grantedFile) throws java.io.IOException {
        long tenant = access.account().tenant();

        // 授权后附件可能被替换，核销时必须重新解析并与原文件比对。
        long file = resolve(selection);
        require(grantedFile == null || grantedFile == file, "文件已变更，请重新申请");
        return files.read(tenant, file, "HANDOVER".equals(selection.type()) ? "image/jpeg" : "application/pdf");
    }

}
