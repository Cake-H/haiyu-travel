package cn.iocoder.yudao.module.haiyu.enums.integration;

/** 只有验签回执可以写入 SUCCESS 或 FAILED。WAIT 为旧数据。 */
public enum MessageState {
    READY, SUBMITTING, REJECTED, UNKNOWN, ACCEPTED, WAIT, SUCCESS, FAILED;

    public static boolean canReceive(String state) {
        return WAIT.name().equals(state) || SUBMITTING.name().equals(state)
                || ACCEPTED.name().equals(state) || UNKNOWN.name().equals(state);
    }
}
