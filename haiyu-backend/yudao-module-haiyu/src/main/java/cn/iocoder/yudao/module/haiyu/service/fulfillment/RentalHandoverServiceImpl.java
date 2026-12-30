package cn.iocoder.yudao.module.haiyu.service.fulfillment;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerCareApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractDispatchApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.ContractSigningApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateFileApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.RentalHandoverApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.RentalHandoverMapper.Task;
import cn.iocoder.yudao.module.haiyu.dal.mysql.fulfillment.RentalHandoverMapper;
import cn.iocoder.yudao.module.haiyu.service.rental.FleetVehicleService;
import cn.iocoder.yudao.module.haiyu.service.rental.RentalStockService;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;

import static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;

/** 交接码绑定订单、门店、客户、任务与方向。核销、证据、车辆和订单在同一事务落库。 */
@Service
@RequiredArgsConstructor
public class RentalHandoverServiceImpl implements RentalHandoverApi {

    private static final int PHOTO_COUNT = 6;
    private final RentalHandoverMapper mapper;
    private final CustomerAccessApi access;
    private final ContractDispatchApi dispatch;
    private final PrivateFileApi attachments;
    private final ContractSigningApi contracts;
    private final FleetVehicleService vehicles;
    private final CustomerCareApi care;
    private final RentalStockService stockService;

    /** 为本人当前可办理的交接任务签发单次核销码。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String issue(String number) {
        var user = access.account();
        var tasks = mapper.lockOwnedTask(user.tenant(), user.member(), number);
        require(tasks.size() == 1, "请等待门店接单后再出示交接码");
        return issueToken(user.tenant(), tasks.get(0));
    }

    /** 补正只能由原订单客户对指定退回任务授权。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String issueCorrection(String number, long task) {
        var user = access.account();
        Task correction = mapper.lockCorrection(user.tenant(), user.member(), number, task);
        require(correction != null, "无可补正的交接凭证");
        return issueToken(user.tenant(), correction);
    }

    /** 同一方向只保留一个有效的客户确认码。 */
    private String issueToken(long tenant, Task task) {
        mapper.invalidate(tenant, task.orderId(), task.type());
        String token = UUID.randomUUID().toString().replace("-", "");
        mapper.insertCode(tenant, task.orderId(), task.id(), task.customer(), task.store(), task.type(), token);
        return token;
    }

    /** 把交接码转换为供门店设备扫描的二维码。 */
    @Override
    public String qr(String token) throws IOException, com.google.zxing.WriterException {
        var matrix = new QRCodeWriter().encode(token, BarcodeFormat.QR_CODE, 360, 360);
        var image = new BufferedImage(360, 360, BufferedImage.TYPE_BYTE_BINARY);
        for (int y = 0; y < 360; y++) {
            for (int x = 0; x < 360; x++) {
                image.setRGB(x, y, matrix.get(x, y) ? 0 : 0xffffff);
            }
        }
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    /** 在同一事务中处理交接码、证据和车辆状态，任一步失败均应回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Form form) {
        long staff = access.requireStaff(form.storeId()).id();
        long tenant = TenantContextHolder.getRequiredTenantId();
        var rows = mapper.lockCode(tenant, form.storeId(), form.taskId(), staff, form.token());
        require(rows.size() == 1, "交接码过期、已用或与任务不匹配");
        Task task = rows.get(0);
        require(mapper.selectChanges(tenant, task.orderId()).isEmpty(),"请先处理在途变更再交接车辆");
        verifyFiles(tenant, task.id(), staff, form.photos());
        boolean pickup = task.type() == 1;
        if (task.revision() > 1) {
            require(mapper.countMatchingReadings(tenant, task.id(), task.revision() - 1, form.mileage(), form.energy()) == 1,
                    "补正凭证不可改写已确认的里程和油电");
        } else if (pickup) {
            require(contracts.canPickUp(task.orderId()), "请核对签约状态和实际取车时间");
        }
        int energy = mapper.lockEnergy(tenant, task.store(), task.vehicle());
        List<Long> files = form.photos();
        var handoverKey = new RentalHandoverMapper.GeneratedKey();
        mapper.insertHandover(task.revision(), tenant, UUID.randomUUID().toString(), task.orderId(), task.id(), task.vehicle(), task.store(),
                staff, task.type(), form.mileage(), energy == 2 ? null : form.energy(),
                energy == 2 ? form.energy() : null, files.get(0), files.get(1), files.get(2), files.get(3),
                files.get(4), files.get(5), form.checklist(), handoverKey);
        long handover = handoverKey.getId();
        require(mapper.consume(handover, tenant, form.token()) == 1, "交接码已失效");
        if (task.revision() == 1) {
            complete(tenant, task, staff, form.mileage(), handover);
        }
    }

    /** 核对交接照片是否齐全并属于本次作业。 */
    private void verifyFiles(long tenant, long task, long staff, List<Long> files) {
        require(new HashSet<>(files).size() == PHOTO_COUNT, "凭证缺失或重复");
        attachments.retainHandover(task, staff, files);
    }

    /** 同步写入车辆、交接和订单状态，取车后创建还车任务。 */
    private void complete(long tenant, Task task, long staff, BigDecimal mileage, long handover) {
        boolean pickup = task.type() == 1;
        String reason = pickup ? "取车交接" : "还车验收";
        vehicles.confirm(tenant, task.store(), task.vehicle(), task.orderId(), handover, staff, mileage, pickup);
        require(mapper.completeTask(tenant, task.id()) == 1, "交接任务已变更");
        mapper.insertTaskLog(tenant, task.id(), staff, reason);
        dispatch.advance(tenant, task.orderId(), pickup ? 3 : 4, staff, reason);
        if (pickup) {
            // 取车交接完成后生成还车作业，避免在客户取车前提前派发。
            dispatch.create(tenant, task.orderId(), 3);
        } else {
            stockService.releaseFutureAfterReturn(tenant, task.store(), task.orderId());
            care.scheduleFollowUp(tenant, task.orderId());
        }
    }
}
