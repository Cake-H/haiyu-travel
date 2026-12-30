package cn.iocoder.yudao.module.haiyu.api.rental;

/** 客户身份和门店分派均从受信上下文获取。 */
public interface OrderAccessApi {

    record LockedOrder(long tenant, long id, long customer, long store, long vehicle, int status, int revision,
                       long payable, long deposit, long quote) {
    }

    LockedOrder lock(Long store, String number);

    /** 只读校验当前会员或门店员工对订单的可见性，不加行锁。 */
    LockedOrder find(Long store, String number);

    record Change(int revision, long total, long difference, long penalty, int status, String action,
                  boolean paid, String changeNo, String agreement) {
    }

    /** 与订单锁使用相同的客户及门店授权口径。 */
    java.util.List<Change> history(Long store, String number);
}
