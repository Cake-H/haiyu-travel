package cn.iocoder.yudao.module.haiyu.dal.mysql.rental;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalReviewApi;
import cn.iocoder.yudao.module.haiyu.dal.dataobject.rental.RentalChangeDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RentalReviewMapper extends BaseMapperX<RentalChangeDO> {

    /** 保存门店取消费规则。 */
    int saveCancellation(@Param("tenant") Long tenant, @Param("store") Long store, @Param("tiers") String tiers);

    /** 查询门店费率配置。 */
    List<String> selectRates(@Param("tenant") Long tenant, @Param("store") Long store);

    /** 查询授权门店车型模板。 */
    List<RentalReviewApi.TemplateRow> selectModels(@Param("store") Long store, @Param("tenant") Long tenant);

    /** 查询取消费阶梯。 */
    List<String> selectTiers(@Param("tenant") Long tenant, @Param("store") Long store);

    /** 按门店及业务状态查询复核记录。 */
    List<RentalReviewApi.ReviewRow> selectReviews(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("after") Long after, @Param("kind") String kind);

    /** 校验门店凭证归属及照片位置。 */
    List<Long> selectPhoto(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("handover") Long handover, @Param("slot") Integer slot);

    /** 追加审批人、业务对象及审核原因。 */
    int insertReview(@Param("tenant") Long tenant, @Param("store") Long store, @Param("actor") Long actor,
            @Param("action") String action, @Param("target") Long target, @Param("reason") String reason);

    /** 按门店和申请人回避条件锁定待退回变更。 */
    List<Long> lockDeclinable(@Param("tenant") Long tenant, @Param("store") Long store,
            @Param("changeId") Long changeId, @Param("staff") Long staff);

    /** 按原状态复核变更，零行表示冲突。 */
    int approveChange(@Param("tenant") Long tenant, @Param("store") Long store, @Param("changeId") Long changeId,
            @Param("staff") Long staff);

    /** 定位变更需释放的订单。 */
    List<Long> selectReleaseOrders(@Param("tenant") Long tenant, @Param("changeId") Long changeId);

    /** 核对门店下已批准变更的数量。 */
    Integer countApproved(@Param("tenant") Long tenant, @Param("changeId") Long changeId, @Param("store") Long store);

    /** 保存门店费率，金额单位分。 */
    int saveRates(@Param("tenant") Long tenant, @Param("store") Long store, @Param("hourly") Long hourly,
            @Param("cap") Long cap, @Param("energy") Long energy, @Param("included") Long included,
            @Param("excess") Long excess);

}
