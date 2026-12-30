package cn.iocoder.yudao.module.haiyu.api.customer;

import java.time.LocalDateTime;
import java.util.List;

/** C 端只可见会员本人消息。B 端只可见本人的租户级和当前授权门店消息。 */
public interface CustomerCenterApi {

    record Notice(long id, String title, String content, boolean read, String time) {
    }

    record Campaign(long id, String name, String description, LocalDateTime end, String image) {
    }

    record Item(String number, String title, LocalDateTime time) {
    }

    List<Notice> notices(Long store);

    void read(Long store, long id);

    List<Campaign> campaigns(long store);

    List<Item> queue(long store);

    List<String> publishedFaq(long store);

}
