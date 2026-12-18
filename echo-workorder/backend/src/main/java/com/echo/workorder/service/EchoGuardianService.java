package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.common.PageResult;
import com.echo.workorder.common.Roles;
import com.echo.workorder.common.TicketStatus;
import com.echo.workorder.dto.EchoGuardianView;
import com.echo.workorder.dto.EchoGuardianView.SlaTicket;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.TicketRecheck;
import com.echo.workorder.entity.User;
import com.echo.workorder.mapper.RecheckMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * v1.6 值守台。SLA 是透明承诺，不是黑箱预测：
 * CRITICAL 接单15分/处理2h，HIGH 30分/8h，NORMAL 4h/24h，LOW 24h/72h。
 * “接单倒计时”从提交起算到首次派单；“处理倒计时”从提交起算到完成维修。
 * 待验收由报修人决定，SLA计时暂停，不把用户等待算作技师超时。
 * 复诊数据来自 ticket_recheck 真实记录，复发返修票只加一次。
 */
@Service
@RequiredArgsConstructor
public class EchoGuardianService {
    private final TicketService ticketService;
    private final RecheckMapper recheckMapper;

    public EchoGuardianView overview(User viewer) {
        if (!Roles.DISPATCHER.equals(viewer.getRole())) {
            throw BusinessException.forbidden("回声值守台面向调度员，报修人与技师请使用各自的消息入口");
        }
        recheckMapper.ensurePlans();
        LocalDateTime now = LocalDateTime.now();
        EchoGuardianView view = new EchoGuardianView();
        view.setGeneratedAt(now);
        view.setPolicyNote("SLA为系统公开的透明服务目标：紧急 接单15分/处理2小时；高 30分/8小时；普通 4小时/24小时；低 24小时/72小时。待验收计时暂停，历史实际表现不构成未来承诺。");
        PageResult<Ticket> page = ticketService.list(viewer, null, null, null, null, 1, 50);
        List<SlaTicket> rows = new ArrayList<>();
        for (Ticket t : page.getItems()) {
            if (!(TicketStatus.PENDING_DISPATCH.equals(t.getStatus()) || TicketStatus.PROCESSING.equals(t.getStatus())
                    || TicketStatus.PENDING_ACCEPTANCE.equals(t.getStatus()))) continue;
            SlaTicket row = new SlaTicket();
            row.setTicketId(t.getId()); row.setTicketNo(t.getTicketNo()); row.setTitle(t.getTitle()); row.setUrgency(t.getUrgency());
            row.setStatus(t.getStatus()); row.setAssigneeName(t.getAssigneeName()); row.setLocationName(t.getLocationName());
            boolean dispatching = TicketStatus.PENDING_DISPATCH.equals(t.getStatus());
            int window = windowMinutes(t.getUrgency(), dispatching);
            row.setWindowMinutes(window);
            row.setPhase(dispatching ? "等待接单" : TicketStatus.PROCESSING.equals(t.getStatus()) ? "处理中" : "待验收 · 计时暂停");
            if (TicketStatus.PENDING_ACCEPTANCE.equals(t.getStatus())) {
                row.setDueAt(t.getResolvedAt() == null ? t.getCreatedAt().plusMinutes(window) : t.getResolvedAt().plusMinutes(window));
                row.setState("PAUSED");
                row.setRemainingMinutes(0);
                view.setSlaPaused(view.getSlaPaused() + 1);
            } else {
                LocalDateTime due = t.getCreatedAt().plusMinutes(window);
                long remaining = Duration.between(now, due).toMinutes();
                row.setDueAt(due); row.setRemainingMinutes(remaining);
                String state;
                if (remaining < 0) { state = "OVERDUE"; view.setSlaOverdue(view.getSlaOverdue() + 1); }
                else if (remaining <= dueSoonMinutes(window)) { state = "DUE_SOON"; view.setSlaDueSoon(view.getSlaDueSoon() + 1); }
                else { state = "ON_TRACK"; view.setSlaOnTrack(view.getSlaOnTrack() + 1); }
                row.setState(state);
                view.setTrackedCount(view.getTrackedCount() + 1);
            }
            rows.add(row);
        }
        rows.sort(Comparator.comparingInt(r -> slaRank(r.getState())));
        view.setSlaTickets(rows);
        List<TicketRecheck> checks = recheckMapper.queryAll();
        view.setRechecks(checks == null ? new ArrayList<>() : checks);
        for (TicketRecheck c : view.getRechecks()) {
            view.setRecheckTotal(view.getRecheckTotal() + 1);
            if ("PENDING".equals(c.getStatus())) {
                view.setRecheckPending(view.getRecheckPending() + 1);
                if (Boolean.TRUE.equals(c.getOverdue())) view.setRecheckPendingOverdue(view.getRecheckPendingOverdue() + 1);
            } else if ("RECOVERED".equals(c.getStatus())) view.setRecheckRecovered(view.getRecheckRecovered() + 1);
            else if ("RECURRED".equals(c.getStatus())) {
                view.setRecheckRecurred(view.getRecheckRecurred() + 1);
                if (!TicketStatus.CLOSED.equals(c.getFollowupTicketStatus()) && !TicketStatus.MERGED.equals(c.getFollowupTicketStatus())) view.setRecurrenceOpen(view.getRecurrenceOpen() + 1);
            }
        }
        int answered = view.getRecheckRecovered() + view.getRecheckRecurred();
        view.setRecoveryRate(answered == 0 ? 0 : Math.round(view.getRecheckRecovered() * 100f / answered));
        return view;
    }

    private int slaRank(String state) {
        if ("OVERDUE".equals(state)) return 0;
        if ("DUE_SOON".equals(state)) return 1;
        if ("ON_TRACK".equals(state)) return 2;
        return 3;
    }

    public static int windowMinutes(String urgency, boolean dispatchPhase) {
        switch (urgency == null ? "NORMAL" : urgency) {
            case "CRITICAL": return dispatchPhase ? 15 : 120;
            case "HIGH": return dispatchPhase ? 30 : 480;
            case "LOW": return dispatchPhase ? 1440 : 4320;
            default: return dispatchPhase ? 240 : 1440;
        }
    }

    public static long dueSoonMinutes(int window) {
        return Math.min(60, Math.max(10, Math.round(window * 0.2)));
    }
}
