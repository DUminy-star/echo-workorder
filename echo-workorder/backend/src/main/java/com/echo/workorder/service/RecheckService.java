package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.common.Roles;
import com.echo.workorder.common.TicketStatus;
import com.echo.workorder.dto.RecheckRequest;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.TicketEvent;
import com.echo.workorder.entity.TicketRecheck;
import com.echo.workorder.entity.User;
import com.echo.workorder.mapper.RecheckMapper;
import com.echo.workorder.mapper.TicketEventMapper;
import com.echo.workorder.mapper.TicketMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * v1.6「回声不息」：验收不是句号。每张真实 CLOSED 工单在闭环后24小时进入复诊；
 * 只有原报修人本人能回答“已康复 / 又出现了”，只答一次。
 * 复发不是抹掉已闭环历史，也不是普通重复票：自动建立一张带 recurrence_of_id 的返修票，
 * 保留原验收与原反馈，同时把紧急程度保底升到 HIGH 并进入调度队列。
 */
@Service
@RequiredArgsConstructor
public class RecheckService {
    private final RecheckMapper recheckMapper;
    private final TicketMapper ticketMapper;
    private final TicketEventMapper eventMapper;

    public List<TicketRecheck> mine(User viewer) {
        requireReporter(viewer);
        recheckMapper.ensurePlans();
        return recheckMapper.findByReporter(viewer.getId());
    }

    @Transactional
    public TicketRecheck respond(Long ticketId, RecheckRequest request, User viewer) {
        requireReporter(viewer);
        recheckMapper.ensurePlans();
        Ticket ticket = ticketMapper.findById(ticketId);
        if (ticket == null) throw BusinessException.notFound("工单不存在或已被移除");
        if (!viewer.getId().equals(ticket.getReporterId())) {
            throw BusinessException.forbidden("只有原报修人本人可以回应这张工单的回声复诊");
        }
        if (!TicketStatus.CLOSED.equals(ticket.getStatus())) {
            throw BusinessException.conflict("只有已闭环的工单才需要回声复诊");
        }
        TicketRecheck plan = recheckMapper.findByTicketId(ticketId);
        if (plan == null) throw BusinessException.notFound("尚未建立复诊计划");
        if (!"PENDING".equals(plan.getStatus())) {
            throw BusinessException.conflict("这张工单的回声复诊已经回答过了，感谢你的认真反馈");
        }
        String note = trimToNull(request.getNote());
        LocalDateTime now = LocalDateTime.now();
        if ("RECOVERED".equals(request.getOutcome())) {
            int changed = recheckMapper.respond(ticketId, viewer.getId(), "RECOVERED", note, now, null);
            if (changed != 1) throw BusinessException.conflict("复诊状态已发生变化，请刷新后重试");
            addEvent(ticketId, viewer.getId(), "RECHECK_RECOVERED",
                    viewer.getDisplayName() + "完成回声复诊：问题没有复发，确认已康复。" + (note == null ? "" : "补充：“" + note + "”"), now);
            ticketMapper.touch(ticketId, now);
            return recheckMapper.findByTicketId(ticketId);
        }
        if (note == null) {
            throw BusinessException.badRequest("问题又出现了，请用一句话告诉调度员这次看到的现象，方便师傅带上合适的工具");
        }
        // 复发 ≠ 普通重复报修：保留原闭环，新建一张带血缘关系的返修票，优先级自动保底 HIGH。
        Ticket recurrence = new Ticket();
        recurrence.setTicketNo("TMP-" + UUID.randomUUID());
        String title = "【复发返修】" + textOr(ticket.getTitle(), "现场问题再次出现");
        recurrence.setTitle(title.length() > 120 ? title.substring(0, 120) : title);
        String desc = "原工单 " + ticket.getTicketNo() + " 经复诊确认问题再次出现。\n复诊补充：" + note
                + "\n上次现场描述：" + textOr(ticket.getDescription(), "见原工单");
        recurrence.setDescription(desc.length() > 2000 ? desc.substring(0, 2000) : desc);
        recurrence.setReporterId(viewer.getId());
        recurrence.setLocationId(ticket.getLocationId());
        recurrence.setLocationText(textOr(ticket.getLocationText(), ticket.getLocationName()));
        recurrence.setCategoryId(ticket.getCategoryId());
        recurrence.setUrgency("LOW".equals(ticket.getUrgency()) || "NORMAL".equals(ticket.getUrgency()) ? "HIGH" : ticket.getUrgency());
        recurrence.setStatus(TicketStatus.PENDING_DISPATCH);
        recurrence.setSafetyFlag(Boolean.TRUE.equals(ticket.getSafetyFlag()));
        recurrence.setSource("TEXT");
        recurrence.setAiSignals("回声复诊确认复发，由原工单 " + ticket.getTicketNo() + " 自动建立返修票；紧急程度保底 HIGH。");
        recurrence.setCreatedAt(now);
        recurrence.setUpdatedAt(now);
        recurrence.setRecurrenceOfId(ticketId);
        ticketMapper.insert(recurrence);
        String newNo = "WO-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + String.format("%04d", recurrence.getId());
        ticketMapper.updateTicketNo(recurrence.getId(), newNo);
        int changed = recheckMapper.respond(ticketId, viewer.getId(), "RECURRED", note, now, recurrence.getId());
        if (changed != 1) throw BusinessException.conflict("复诊状态已发生变化，请刷新后重试");
        addEvent(recurrence.getId(), viewer.getId(), "CREATED",
                "回声复诊发现复发，由原工单 " + ticket.getTicketNo() + " 自动建立关联返修票；保留上次验收，紧急程度保底 HIGH，等待调度派单。", now);
        addEvent(ticketId, viewer.getId(), "RECHECK_RECURRED",
                viewer.getDisplayName() + "在回声复诊中确认问题复发：“" + note + "”。已自动建立关联返修票 " + newNo + "，请优先复盘上次处置。", now);
        ticketMapper.touch(ticketId, now);
        return recheckMapper.findByTicketId(ticketId);
    }

    private void requireReporter(User viewer) {
        if (!Roles.REPORTER.equals(viewer.getRole())) {
            throw BusinessException.forbidden("回声复诊由报修人本人回应");
        }
    }

    private void addEvent(Long ticketId, Long actorId, String type, String content, LocalDateTime now) {
        TicketEvent event = new TicketEvent();
        event.setTicketId(ticketId); event.setActorId(actorId); event.setEventType(type); event.setContent(content); event.setCreatedAt(now);
        eventMapper.insert(event);
    }

    private String trimToNull(String value) { return value == null || value.trim().isEmpty() ? null : value.trim(); }
    private String textOr(String value, String fallback) { return value == null || value.trim().isEmpty() ? fallback : value.trim(); }
}
