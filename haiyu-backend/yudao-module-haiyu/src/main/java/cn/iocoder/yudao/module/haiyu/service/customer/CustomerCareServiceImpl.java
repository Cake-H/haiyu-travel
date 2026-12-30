package cn.iocoder.yudao.module.haiyu.service.customer;

import cn.iocoder.yudao.module.haiyu.enums.customer.TicketStatusEnum;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerAccessApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerCareApi;
import cn.iocoder.yudao.module.haiyu.api.customer.CustomerProfileApi;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateEvidenceApi;
import cn.iocoder.yudao.module.haiyu.api.rental.RentalOrderQueryApi;
import cn.iocoder.yudao.module.haiyu.dal.mysql.customer.CustomerCareMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.haiyu.enums.ErrorCodeConstants.CUSTOMER_REQUEST_INVALID;

/** 管理客户工单、订单评价、回访及违章记录。 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class CustomerCareServiceImpl implements CustomerCareApi {

    private static final int MINI_SOURCE = 1;
    private static final int HELP_SOURCE = 5;
    private static final int COMPLAINT = 2;
    private static final int RESCUE = 3;
    private static final int RESCUE_MINUTES = 15;
    private static final int STANDARD_MINUTES = 1440;
    private static final int REPLY = 1;
    private static final int ASSIGN = 2;
    private static final int ESCALATE = 3;
    private static final int CLOSE = 4;
    private static final int STAFF_ACTOR = 1;
    private static final int CUSTOMER_ACTOR = 2;

    private final CustomerCareMapper mapper;
    private final CustomerAccessApi access;
    private final RentalOrderQueryApi orders;
    private final PrivateEvidenceApi files;
    private final CustomerProfileApi profiles;

    /** 按门店授权返回客户概要，敏感字段脱敏展示。 */
    @Override
    public Customer customer(Lookup form) {
        var user = access.customer(form.storeId(), form.phone());
        var profile = profiles.lookup(form.storeId(), user.member());
        var counts = profile.summary();
        return new Customer(user.nickname(), user.mobile(), access.qualified(user), counts.restricted(), profile.orders(),
                counts.violations(), counts.damage(), counts.invoices(), counts.tickets());
    }

    /** 校验订单归属和评价状态，防止重复评价。 */
    @Override
    public void review(Review form) {
        var o = orders.lock(null, form.number());
        require(o.status() == 7 && mapper.selectReview(o.tenant(), o.id()).isEmpty(), "订单未完成或已评价");
        var reviewKey = new CustomerCareMapper.GeneratedKey();
        require(mapper.insertReview(form.service(), form.vehicle(), form.store(), form.tags(), form.content(),
                o.tenant(), o.id(), reviewKey) == 1, "订单状态已变化，评价未登记");
        if (form.photo() != null) {
            files.attach(o.tenant(), access.account().member(), form.photo(), "REVIEW", reviewKey.getId(), "IMAGE");
        }
    }

    /** 按员工所属门店登记订单回访。 */
    @Override
    public void follow(Follow form) {
        var o = orders.lock(form.storeId(), form.number());
        long actor = access.requireStaff(o.store()).id();
        require(mapper.followUp(actor, form.score(), form.nps(), form.note(), o.tenant(), o.id(), o.store()) == 1,
                "暂无可登记的回访任务");
    }

    /** 记录订单关联违章和证明材料。 */
    @Override
    public void violation(Violation form) {
        var o = orders.lock(form.storeId(), form.number());
        require(form.deadline().isAfter(form.time()), "截止时间须晚于发生时间");
        var violationKey = new CustomerCareMapper.GeneratedKey();
        require(mapper.insertViolation(UUID.randomUUID().toString(), form.time(), form.deadline(), form.location(), form.note(),
                form.photo(), form.fine(), o.tenant(), o.id(), violationKey) == 1, "发生时间不在实际租期内");
        files.attach(o.tenant(), access.account().member(), form.photo(), "VIOLATION", violationKey.getId(), "EVIDENCE");
    }

    /** 按本人或作业范围读取订单违章。 */
    @Override
    public List<Penalty> violations(String number, Long storeId) {
        var o = orders.lock(storeId, number);
        return mapper.selectViolations(o.tenant(), o.id(), o.customer()).stream()
                .map(row -> new Penalty(row.number(), row.time(), row.deadline(), row.location(),
                row.note(), row.fine(), row.deduction(), row.status())).toList();
    }

    /** 创建客户工单并关联可选订单及附件。 */
    @Override
    public long create(Issue form) {
        var user = access.account();
        long tenant = user.tenant();
        require(!user.mobile().isBlank(), "请先绑定手机号");
        long customer = profiles.resolve(form.storeId(), user.member());
        Long id = null;

        // 关联订单的工单必须先校验订单归属，不能把任意订单挂到客户名下。
        if (form.number() != null && !form.number().isBlank()) {
            var order = orders.lock(null, form.number());
            require(order.store() == form.storeId(), "订单与门店不匹配");
            id = order.id();
        }
        String subject = switch (form.type()) {
            case COMPLAINT -> "服务投诉";
            case RESCUE -> "用车救援";
            default -> "租车咨询";
        };
        var ticketKey = new CustomerCareMapper.GeneratedKey();
        require(mapper.insertTicket(tenant, UUID.randomUUID().toString(), customer, form.storeId(), id, form.type(),
                form.fromHelp() ? HELP_SOURCE : MINI_SOURCE, subject, form.text(),
                form.type() == RESCUE ? RESCUE_MINUTES : STANDARD_MINUTES, ticketKey) == 1
                && ticketKey.getId() != null, "工单创建失败");
        long ticket = ticketKey.getId();
        if (form.photo() != null) {
            files.attach(tenant, user.member(), form.photo(), "TICKET", ticket, "EVIDENCE");
        }
        return ticket;
    }

    /** 按客户身份或门店权限列出可见工单。 */
    @Override
    public List<Ticket> tickets(Long storeId) {
        return visible(storeId, null);
    }

    /** 检查工单归属和员工可处理范围。 */
    private List<Ticket> visible(Long storeId, Long ticket) {
        var user = access.account();
        var staff = storeId == null ? null : access.requireStaff(storeId);
        boolean dispatch = staff != null && staff.dispatcher();
        return mapper.selectTickets(user.tenant(), ticket, storeId, user.member(), dispatch, staff == null ? null : staff.id()).stream()
                .map(row -> new Ticket(row.id(), row.number(), row.subject(), row.text(),
                row.type(), row.status(), row.late(), row.assignee(), dispatch, row.orderNo())).toList();
    }

    /** 读取当前身份有权查看的工单。 */
    private Ticket ticket(Long storeId, long id) {
        var tickets = visible(storeId, id);
        require(tickets.size() == 1, "无权处理此工单");
        return tickets.get(0);
    }

    /** 按处理顺序展示工单沟通记录。 */
    @Override
    public List<Log> history(long ticketId, Long storeId) {
        ticket(storeId, ticketId);
        return mapper.selectHistory(access.account().tenant(), ticketId).stream()
                .map(row -> new Log(row.actor(), row.action(), row.text(), row.time())).toList();
    }

    /** 区分客户与门店员工的操作身份，按工单归属处理回复。 */
    @Override
    public void reply(Reply form) {
        var item = ticket(form.storeId(), form.ticketId());
        boolean customer = form.storeId() == null;
        require(item.status() != TicketStatusEnum.CLOSED.getStatus() && (!customer || form.action() == REPLY),
                "结单后不可修改或无此权限");
        var user = access.account();
        Long assignee = item.assignee();
        int status = item.status();
        if (form.action() == ASSIGN) {
            require(item.dispatch() && form.employee() != null && access.onDuty(form.storeId()).stream()
                    .anyMatch(staff -> staff.id() == form.employee()), "请选择本店在岗员工");
            status = TicketStatusEnum.PROCESSING.getStatus();
            assignee = form.employee();
        } else if (form.action() == ESCALATE) {
            status = TicketStatusEnum.ESCALATED.getStatus();
        } else if (form.action() == CLOSE) {
            status = TicketStatusEnum.CLOSED.getStatus();
        } else {
            require(form.action() == REPLY, "工单操作无效");
        }
        long actor = customer ? user.member() : access.requireStaff(form.storeId()).id();
        if (status != item.status() || !Objects.equals(assignee, item.assignee())) {
            require(mapper.updateTicket(status, assignee, user.tenant(), form.ticketId(), item.status()) == 1,
                    "工单状态已变更");
        }
        require(mapper.insertLog(user.tenant(), form.ticketId(), actor, customer ? CUSTOMER_ACTOR : STAFF_ACTOR,
                form.action(), form.text()) == 1, "工单记录写入失败");
    }

    /** 仅使用原订单的客户和门店，不允许外部指定回访对象。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void scheduleFollowUp(long tenant, long order) {
        require(!TenantContextHolder.isIgnore() && tenant == TenantContextHolder.getRequiredTenantId(), "回访归属无效");
        require(mapper.insertFollowUp(tenant, order) == 1, "回访计划登记失败");
    }

    /** 原违章与扣款分录在同一事务，金额或处理状态变化即回滚。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void recordDeduction(long tenant, long order, long violation, long amount, boolean reverse) {
        require(!TenantContextHolder.isIgnore() && tenant == TenantContextHolder.getRequiredTenantId()
                && mapper.recordDeduction(tenant, order, violation, amount, reverse) == 1, "违章处理状态已变化");
    }

    /** 客户服务保留原参数错误码和业务提示。 */
    private static void require(boolean valid, String message) {
        if (!valid) {
            throw exception(CUSTOMER_REQUEST_INVALID, message);
        }
    }
}
