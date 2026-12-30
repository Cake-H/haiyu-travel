package cn.iocoder.yudao.module.haiyu.api.customer;

import java.util.List;

public interface CustomerRequestApi {

    record Summary(String number, String type, int status, byte[] result, long entity, boolean authorized) {
    }

    record Heading(long id, byte[] name, long customer) {
    }

    List<Summary> requests();

    List<Heading> headings();

    String expiry();

    boolean owns(long customer);

}
