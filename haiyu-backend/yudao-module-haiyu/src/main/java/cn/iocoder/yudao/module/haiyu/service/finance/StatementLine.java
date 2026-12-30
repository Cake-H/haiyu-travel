package cn.iocoder.yudao.module.haiyu.service.finance;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.FINANCE_REQUEST_INVALID;
import static cn.iocoder.yudao.module.haiyu.service.finance.FinanceValidation.require;

/** 规范化账单每行对应一个原支付分项，金额为有符号整数分，禁止推断或按比例拆分。 */
record StatementLine(String trade, String order, int line, long provider, Long bank, String currency) {

    private static final String HEADER = "tradeNo,orderNo,lineNo,providerCent,bankCent,currency";
    private static final int COLUMNS = 6;
    private static final int MAX_BYTES = 4 * 1024 * 1024;

    /** 仅接受固定列和标识符，不对未知厂商列、币种或金额做隐式转换。 */
    static List<StatementLine> parse(byte[] content) {
        require(content != null && content.length > 0 && content.length <= MAX_BYTES, "账单大小无效");
        String csv = new String(content, StandardCharsets.UTF_8);
        require(HEADER.equals(csv.lines().findFirst().orElse(null)), "账单列不匹配");
        return csv.lines().skip(1).map(StatementLine::read).toList();
    }

    /** 空银行栏保留为空，零金额与缺失证据分别核对。 */
    private static StatementLine read(String row) {
        String[] fields = row.split(",", -1);
        require(fields.length == COLUMNS && fields[0].matches("[A-Za-z0-9._:-]{1,128}")
                && fields[1].matches("[A-Za-z0-9._:-]{1,40}") && fields[5].matches("[A-Z]{3}"), "账单行无效");
        try {
            int line = Integer.parseInt(fields[2]);
            require(line > 0, "分项行号无效");
            return new StatementLine(fields[0], fields[1], line, Long.parseLong(fields[3]),
                    fields[4].isEmpty() ? null : Long.valueOf(fields[4]), fields[5]);
        } catch (NumberFormatException ex) {
            throw exception(FINANCE_REQUEST_INVALID, "请核对分项行号及分单位金额");
        }
    }
}
