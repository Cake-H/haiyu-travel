package cn.iocoder.yudao.module.haiyu.api.fulfillment;

import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;

import java.util.List;

/** 任务状态只允许从待派单或待接单进入执行中，操作和流水同事务。 */
public interface FulfillmentTaskApi {

    record Task(long id, String number, int type, int status, String plan,
                       boolean canAccept, boolean canInspect, boolean canAssign, Long assignee) {
    }

    record Vehicle(long id, String plate, int status, String model, String mileage) {
    }

    List<Task> tasks(long store);

    List<CustomerAccessApi.Operator> operators(long store);

    void assign(long store, long task, Long previous, long employee);

    void accept(long store, long task);

    List<Vehicle> vehicles(long store);

    void incident(long store, String number, int type, String note);
}
