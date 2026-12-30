package cn.iocoder.yudao.module.haiyu.service.mini.customer;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerCenterApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOfferApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 按会员与门店身份组织通知和运营信息。 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class MiniCenterService {

    private final CustomerCenterApi center;
    private final CustomerAccessApi access;
    private final RentalOfferApi catalog;

    public record Notice(long id, String title, String content, boolean read, String time) {}
    public record Read(@Positive long id, @Positive Long storeId) {}
    public record Campaign(long id, String name, String description, String end, String image) {}
    public record Item(String number, String title, String time) {}

    /** 按会员或员工身份转换通知列表。 */
    public List<Notice> notices(Long storeId) {
        access.account();
        return center.notices(storeId).stream().map(item ->
                new Notice(item.id(), item.title(), item.content(), item.read(), item.time())).toList();
    }

    /** 按当前身份标记指定通知已读。 */
    public void read(Read form) {
        access.account();
        center.read(form.storeId(), form.id());
    }

    /** 校验门店可见性后展示活动。 */
    public List<Campaign> campaigns(long storeId) {
        access.account();
        var store = catalog.active(storeId);
        return center.campaigns(storeId).stream().map(item -> new Campaign(item.id(), item.name(),
                item.description(), RentalOrderQueryApi.local(item.end(), store.zone()), item.image())).toList();
    }

    /** 通过门店员工身份校验后读取待办，普通会员不得查询。 */
    public List<Item> queue(long storeId) {
        access.requireStaff(storeId);
        var store = catalog.active(storeId);
        return center.queue(storeId).stream().map(item ->
                new Item(item.number(), item.title(), RentalOrderQueryApi.local(item.time(), store.zone()))).toList();
    }

}
