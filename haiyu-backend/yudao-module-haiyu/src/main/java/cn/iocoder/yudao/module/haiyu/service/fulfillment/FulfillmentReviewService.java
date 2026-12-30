package cn.iocoder.yudao.module.haiyu.service.fulfillment;

import cn.iocoder.yudao.module.haiyu.api.rental.RentalReviewApi.Review;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalReviewApi.Template;

/** 后台已核验门店权限，履约更新与审核记录在同一事务中生效。 */
public interface FulfillmentReviewService {

    /** 按待审状态和作业人回避条件审核交接。 */
    int reviewHandover(Review form, long reviewer, boolean approved);

    /** 核验未处理异常及计费条件后记录责任。 */
    int resolveIncident(Review form, long reviewer);

    /** 同店同车型串行切换有效签约模板。 */
    void publishTemplate(Template form);
}
