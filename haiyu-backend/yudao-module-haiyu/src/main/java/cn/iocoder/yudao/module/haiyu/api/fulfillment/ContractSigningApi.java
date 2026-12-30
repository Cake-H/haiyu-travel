package cn.iocoder.yudao.module.haiyu.api.fulfillment;

import cn.iocoder.yudao.module.haiyu.api.integration.MiniRequestApi.Work;

/** 订单须先完成本人或门店授权并加锁。 */
public interface ContractSigningApi {

    record Signed(int status, String terms, String number, boolean archived) {
    }

    record Template(long id, long account, String text, String reference, String digest) {
    }

    record Draft(Template template, String fields) {
    }

    Signed current(long order, int revision);

    Template template(long order);

    Draft prepare(long order, int revision, long template, String digest);

    void register(long order, int revision, Template template, String request);

    void check(Work work);

    void reject(Work work);

    void pending(Work work);

    void archive(Work work, String reference, long file);

    java.util.List<Long> pendingDispatch(long cursor);

    /** 核实取车时合同版本和租期。 */
    boolean canPickUp(long orderId);

    /** 本次变更是否已归档有效补充协议。 */
    boolean hasAmendment(long changeId);

    /** 为已签订单的变更生成渠道任务。 */
    void registerChange(long changeId);

    record Agreement(long id, long orderId, long customerId, long contractId, int contractRevision) {
    }

    /** 同事务锁定变更、当前订单和有效签约版本。 */
    Agreement lockAgreement(long id, String number, long account, String reference, long amount, boolean cancel);

    /** 仅作废已锁定且符合取消申请的合同。 */
    void voidContract(Agreement agreement);
}
