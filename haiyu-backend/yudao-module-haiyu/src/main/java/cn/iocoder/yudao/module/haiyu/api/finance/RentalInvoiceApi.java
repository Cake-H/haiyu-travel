package cn.iocoder.yudao.module.haiyu.api.finance;

import cn.iocoder.yudao.module.haiyu.api.integration.MiniRequestApi.Work;

import java.util.List;

public interface RentalInvoiceApi {

    record Title(int type, byte[] name, byte[] tax) {
    }

    record Bill(long id, String number, long amount, int status) {
    }

    long customer();

    long save(long customer, Title title, byte[] digest);

    List<Bill> bills(long order, long customer);

    Title title(long customer, long id);

    long submit(long order, long customer, String number, long title, Long original, byte[] snapshot);

    void check(Work work);

    void reject(Work work);

    void archive(Work work, String reference, long file, String invoiceCode);

    /** 仅审批门店的开票请求，出票结果由渠道确认。 */
    int approveInvoice(long store, long invoice);
}
