package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.common.PageResult;
import com.echo.workorder.common.Roles;
import com.echo.workorder.common.TicketStatus;
import com.echo.workorder.common.Urgency;
import com.echo.workorder.dto.AcceptRequest;
import com.echo.workorder.dto.AssignRequest;
import com.echo.workorder.dto.CreateTicketRequest;
import com.echo.workorder.dto.ProgressRequest;
import com.echo.workorder.dto.ReopenRequest;
import com.echo.workorder.dto.ResolveRequest;
import com.echo.workorder.dto.ResonateRequest;
import com.echo.workorder.dto.SimilarCaseView;
import com.echo.workorder.entity.FaultCategory;
import com.echo.workorder.entity.Location;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.TicketEvent;
import com.echo.workorder.entity.TicketResonance;
import com.echo.workorder.entity.User;
import com.echo.workorder.entity.VoiceRecord;
import com.echo.workorder.mapper.ReferenceMapper;
import com.echo.workorder.mapper.TicketEventMapper;
import com.echo.workorder.mapper.TicketMapper;
import com.echo.workorder.mapper.ResonanceMapper;
import com.echo.workorder.mapper.UserMapper;
import com.echo.workorder.mapper.VoiceRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TicketService {
    private final TicketMapper ticketMapper;
    private final TicketEventMapper eventMapper;
    private final VoiceRecordMapper voiceMapper;
    private final ReferenceMapper referenceMapper;
    private final UserMapper userMapper;
    private final ResonanceMapper resonanceMapper;

    private static final Set<String> VALID_STATUS = new HashSet<>(Arrays.asList(
            TicketStatus.PENDING_DISPATCH, TicketStatus.PROCESSING,
            TicketStatus.PENDING_ACCEPTANCE, TicketStatus.CLOSED, TicketStatus.MERGED));

    public PageResult<Ticket> list(User viewer, String status, String urgency, Long categoryId,
                                   String keyword, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        if (status != null && !status.trim().isEmpty() && !VALID_STATUS.contains(status.trim())) {
            throw BusinessException.badRequest("不支持的工单状态");
        }
        if (urgency != null && !urgency.trim().isEmpty() && !Urgency.isValid(urgency.trim())) {
            throw BusinessException.badRequest("不支持的紧急程度");
        }
        String safeStatus = trimToNull(status);
        String safeUrgency = trimToNull(urgency);
        String safeKeyword = trimToNull(keyword);
        long total = ticketMapper.count(safeStatus, safeUrgency, categoryId, safeKeyword, viewer.getId(), viewer.getRole());
        if (total == 0) {
            return PageResult.of(Collections.emptyList(), 0, safePage, safeSize);
        }
        List<Ticket> items = ticketMapper.search(safeStatus, safeUrgency, categoryId, safeKeyword,
                viewer.getId(), viewer.getRole(), (safePage - 1) * safeSize, safeSize);
        return PageResult.of(items, total, safePage, safeSize);
    }

    public Ticket detail(Long id, User viewer) {
        Ticket ticket = requireTicket(id);
        assertCanView(viewer, ticket);
        return fillDetail(ticket);
    }

    private Ticket fillDetail(Ticket ticket) {
        ticket.setEvents(eventMapper.listByTicketId(ticket.getId()));
        ticket.setVoices(voiceMapper.listByTicketId(ticket.getId()));
        ticket.setMergedTickets(ticketMapper.findMergedChildren(ticket.getId()));
        ticket.setResonances(resonanceMapper.listByTicketId(ticket.getId()));
        return ticket;
    }

    /**
     * 回声聚合：把较早创建、同地点同类别的待派单重复报修并入当前主工单。
     * 主工单吸收对方的紧急程度、安全标记、报修原声与事件留痕，子票保留只读追溯入口。
     */
    @Transactional
    public Ticket merge(Long id, Long targetTicketId, User viewer) {
        requireRole(viewer, Roles.DISPATCHER, "只有调度员可以执行并单");
        if (id.equals(targetTicketId)) {
            throw BusinessException.badRequest("不能把工单并入它自己");
        }
        Ticket source = requireTicket(id);
        Ticket target = requireTicket(targetTicketId);
        if (!TicketStatus.PENDING_DISPATCH.equals(source.getStatus())) {
            throw BusinessException.conflict("只有待派单的重复报修可以并入其他工单");
        }
        if (!TicketStatus.PENDING_DISPATCH.equals(target.getStatus())
                && !TicketStatus.PROCESSING.equals(target.getStatus())) {
            throw BusinessException.conflict("只能并入待派单或处理中的主工单");
        }
        if (source.getLocationId() == null || !source.getLocationId().equals(target.getLocationId())
                || !source.getCategoryId().equals(target.getCategoryId())) {
            throw BusinessException.conflict("只能合并同地点、同类别的重复报修");
        }
        if (target.getCreatedAt().isAfter(source.getCreatedAt())
                || (target.getCreatedAt().isEqual(source.getCreatedAt()) && target.getId() > source.getId())) {
            throw BusinessException.conflict("请把较新的重复报修并入更早创建的主工单");
        }
        LocalDateTime now = LocalDateTime.now();
        if (ticketMapper.markMerged(id, targetTicketId, now) != 1) {
            throw BusinessException.conflict("工单状态已发生变化，请刷新后重试");
        }
        String mergedUrgency = Urgency.rank(source.getUrgency()) > Urgency.rank(target.getUrgency())
                ? source.getUrgency() : target.getUrgency();
        boolean mergedSafety = Boolean.TRUE.equals(source.getSafetyFlag()) || Boolean.TRUE.equals(target.getSafetyFlag());
        if (ticketMapper.absorbEcho(targetTicketId, mergedUrgency, mergedSafety, now) != 1) {
            throw BusinessException.conflict("主工单状态已发生变化，无法并单，请刷新后重试");
        }
        // 把重复票的报修原声迁移到主工单，保留录音证据链。
        voiceMapper.reassignTicket(id, targetTicketId);
        long echoes = ticketMapper.countMergedChildren(targetTicketId);
        addEvent(id, viewer.getId(), "MERGED",
                "重复报修已并入主工单 " + target.getTicketNo() + "，后续处理与验收以主工单为准。", now);
        String summary = abbreviate(source.getDescription(), 100);
        addEvent(targetTicketId, viewer.getId(), "ECHO_MERGED",
                "收到重复报修回声：" + source.getTicketNo() + "（" + source.getReporterName() + "）反映“" + summary
                        + "”。原声已并入本单，主工单优先级取两者较高值，累计回声 " + echoes + " 条。", now);
        return fillDetail(requireTicket(id));
    }

    /** 供调度员在详情页查看可并入的较早同类主工单。 */
    public List<Ticket> mergeCandidates(Long id, User viewer) {
        requireRole(viewer, Roles.DISPATCHER, "只有调度员可以查看并单建议");
        Ticket ticket = requireTicket(id);
        if (!TicketStatus.PENDING_DISPATCH.equals(ticket.getStatus())
                || ticket.getLocationId() == null || ticket.getCategoryId() == null) {
            return Collections.emptyList();
        }
        return ticketMapper.findMergeCandidates(id, ticket.getCategoryId(), ticket.getLocationId(), ticket.getCreatedAt());
    }

    /** 历史回声：同类别已闭环案例，所有能查看当前工单的登录角色均可读取。 */
    public List<SimilarCaseView> similarCases(Long id, User viewer) {
        Ticket ticket = requireTicket(id);
        assertCanView(viewer, ticket);
        return ticketMapper.findSimilarCases(id, ticket.getCategoryId(), ticket.getLocationId());
    }

    /**
     * v1.2 回声共鸣：另一位报修人不必再建一张重复票，可以用一句话和／或尚未提交的草稿原声
     * 为既有在办工单“作证”。写票人只能共鸣一次；原声真实迁移到主工单，成为可回放的证据。
     */
    @Transactional
    public Ticket resonate(Long id, ResonateRequest request, User viewer) {
        requireRole(viewer, Roles.REPORTER, "只有报修人可以发出共鸣回声");
        Ticket target = requireTicket(id);
        if (viewer.getId().equals(target.getReporterId())) {
            throw BusinessException.conflict("这是你自己提交的工单，无需重复共鸣");
        }
        if (!Arrays.asList(TicketStatus.PENDING_DISPATCH, TicketStatus.PROCESSING,
                TicketStatus.PENDING_ACCEPTANCE).contains(target.getStatus())) {
            throw BusinessException.conflict("这条报修已经闭环，暂不能再加入新的共鸣");
        }
        if (resonanceMapper.countByTicketAndReporter(id, viewer.getId()) > 0) {
            throw BusinessException.conflict("你已经为这条报修发过一声共鸣了");
        }
        String note = trimToNull(request == null ? null : request.getNote());
        if (note == null) {
            note = "我也遇到了同样的问题，希望一并处理。";
        }
        Long voiceId = null;
        LocalDateTime now = LocalDateTime.now();
        if (request != null && request.getVoiceId() != null) {
            VoiceRecord voice = voiceMapper.findById(request.getVoiceId());
            if (voice == null || !viewer.getId().equals(voice.getUploaderId())) {
                throw BusinessException.badRequest("这段语音不存在或不属于当前账号");
            }
            if (voice.getTicketId() != null || !"DRAFT".equals(voice.getKind())) {
                throw BusinessException.conflict("这段语音已经用于其他报修，请重新录制或去掉语音后共鸣");
            }
            if (!"SUCCESS".equals(voice.getStatus())) {
                throw BusinessException.badRequest("语音尚未识别成功，暂时不能作为原声共鸣");
            }
            if (voiceMapper.attachToTicket(voice.getId(), id, viewer.getId(), "REPORT") != 1) {
                throw BusinessException.conflict("原声状态已变化，请重新录制或去掉语音后共鸣");
            }
            voiceId = voice.getId();
        }
        TicketResonance resonance = new TicketResonance();
        resonance.setTicketId(id);
        resonance.setReporterId(viewer.getId());
        resonance.setNote(note.trim());
        resonance.setVoiceId(voiceId);
        resonance.setCreatedAt(now);
        try {
            resonanceMapper.insert(resonance);
        } catch (DuplicateKeyException e) {
            throw BusinessException.conflict("你已经为这条报修发过一声共鸣了");
        }
        long total = resonanceMapper.countByTicketId(id);
        addEvent(id, viewer.getId(), "RESONATED",
                "收到一声共鸣：" + viewer.getDisplayName() + " 补充“" + abbreviate(note, 160) + "”"
                        + (voiceId != null ? "，并附上本人报修原声。" : "。") + "累计共鸣 " + total + " 声。", now);
        ticketMapper.touch(id, now);
        return fillDetail(requireTicket(id));
    }

    @Transactional
    public Ticket create(CreateTicketRequest request, User viewer) {
        if (!Roles.REPORTER.equals(viewer.getRole())) {
            throw BusinessException.forbidden("当前账号不能提交报修，请使用报修人账号");
        }
        String urgency = request.getUrgency() == null ? "" : request.getUrgency().trim();
        if (!Urgency.isValid(urgency)) {
            throw BusinessException.badRequest("请选择有效的紧急程度");
        }
        FaultCategory category = referenceMapper.findCategory(request.getCategoryId());
        if (category == null || !Boolean.TRUE.equals(category.getActive())) {
            throw BusinessException.badRequest("所选故障类型不存在");
        }
        Location location = null;
        if (request.getLocationId() != null) {
            location = referenceMapper.findLocation(request.getLocationId());
            if (location == null || !Boolean.TRUE.equals(location.getActive())) {
                throw BusinessException.badRequest("所选地点不存在");
            }
        }
        VoiceRecord voice = null;
        if (request.getVoiceId() != null) {
            voice = voiceMapper.findById(request.getVoiceId());
            if (voice == null || !viewer.getId().equals(voice.getUploaderId())) {
                throw BusinessException.badRequest("语音记录不存在或不属于当前账号");
            }
            if (voice.getTicketId() != null) {
                throw BusinessException.conflict("该语音已经关联过工单，请重新录制");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        Ticket ticket = new Ticket();
        ticket.setTicketNo("TMP-" + UUID.randomUUID());
        ticket.setTitle(request.getTitle().trim());
        ticket.setDescription(request.getDescription().trim());
        ticket.setReporterId(viewer.getId());
        ticket.setLocationId(location == null ? null : location.getId());
        String locationText = location != null ? location.getFullName() : trimToNull(request.getLocationText());
        ticket.setLocationText(locationText);
        ticket.setCategoryId(category.getId());
        ticket.setUrgency(urgency);
        ticket.setStatus(TicketStatus.PENDING_DISPATCH);
        ticket.setSafetyFlag(Boolean.TRUE.equals(request.getSafetyFlag()));
        boolean fromVoice = request.getVoiceId() != null || "VOICE".equalsIgnoreCase(request.getSource());
        ticket.setSource(fromVoice ? "VOICE" : "TEXT");
        ticket.setAiConfidence(request.getAiConfidence());
        ticket.setAiSignals(trimToNull(request.getAiSignals()));
        ticket.setCreatedAt(now);
        ticket.setUpdatedAt(now);
        ticketMapper.insert(ticket);
        String ticketNo = "WO-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                + "-" + String.format("%04d", ticket.getId());
        ticketMapper.updateTicketNo(ticket.getId(), ticketNo);
        ticket.setTicketNo(ticketNo);

        if (voice != null) {
            int attached = voiceMapper.attachToTicket(voice.getId(), ticket.getId(), viewer.getId(), "REPORT");
            if (attached != 1) {
                throw BusinessException.conflict("该语音已经关联过工单，请重新录制");
            }
        }
        String createdText = fromVoice
                ? "通过语音提交报修，AI 初步整理为“" + category.getName() + "”"
                : "提交文字报修，归入“" + category.getName() + "”";
        addEvent(ticket.getId(), viewer.getId(), "CREATED", createdText, now);
        return fillDetail(requireTicket(ticket.getId()));
    }

    @Transactional
    public Ticket assign(Long id, AssignRequest request, User viewer) {
        requireRole(viewer, Roles.DISPATCHER, "只有调度员可以派单");
        Ticket ticket = requireTicket(id);
        if (!TicketStatus.PENDING_DISPATCH.equals(ticket.getStatus())
                && !TicketStatus.PROCESSING.equals(ticket.getStatus())) {
            throw BusinessException.conflict("当前工单状态不能派单");
        }
        User tech = userMapper.findById(request.getAssigneeId());
        if (tech == null || !Roles.TECHNICIAN.equals(tech.getRole()) || !Boolean.TRUE.equals(tech.getActive())) {
            throw BusinessException.badRequest("所选维修人员不存在或不可用");
        }
        LocalDateTime now = LocalDateTime.now();
        int changed = ticketMapper.assign(id, tech.getId(), now);
        if (changed != 1) {
            throw BusinessException.conflict("工单状态已发生变化，请刷新后重试");
        }
        String content;
        if (ticket.getAssigneeId() == null) {
            content = viewer.getDisplayName() + "将工单派给" + tech.getDisplayName();
        } else if (ticket.getAssigneeId().equals(tech.getId())) {
            content = viewer.getDisplayName() + "确认继续由" + tech.getDisplayName() + "处理";
        } else {
            content = viewer.getDisplayName() + "将工单改派给" + tech.getDisplayName();
        }
        String note = trimToNull(request.getNote());
        if (note != null) {
            content += "；派单备注：" + note;
        }
        addEvent(id, viewer.getId(), "ASSIGNED", content, now);
        return fillDetail(requireTicket(id));
    }

    @Transactional
    public Ticket addProgress(Long id, ProgressRequest request, User viewer) {
        requireRole(viewer, Roles.TECHNICIAN, "只有维修人员可以更新处理进展");
        Ticket ticket = requireTicket(id);
        assertAssignedTechnician(ticket, viewer);
        if (!TicketStatus.PROCESSING.equals(ticket.getStatus())) {
            throw BusinessException.conflict("当前工单不在处理中，不能追加处理进展");
        }
        String content = trimToNull(request.getContent());
        if (request.getVoiceId() != null) {
            VoiceRecord voice = voiceMapper.findById(request.getVoiceId());
            if (voice == null || !viewer.getId().equals(voice.getUploaderId()) || voice.getTicketId() != null) {
                throw BusinessException.badRequest("语音进展记录不存在或已使用");
            }
            int attached = voiceMapper.attachToTicket(voice.getId(), id, viewer.getId(), "PROGRESS");
            if (attached != 1) {
                throw BusinessException.conflict("语音进展记录已经使用，请重新录制");
            }
            content = trimToNull(voice.getTranscript());
        }
        if (content == null) {
            throw BusinessException.badRequest("请填写进展说明，或先录制一段语音");
        }
        LocalDateTime now = LocalDateTime.now();
        addEvent(id, viewer.getId(), "PROGRESS", content, now);
        ticketMapper.touch(id, now);
        return fillDetail(requireTicket(id));
    }

    @Transactional
    public Ticket resolve(Long id, ResolveRequest request, User viewer) {
        requireRole(viewer, Roles.TECHNICIAN, "只有维修人员可以提交完成");
        Ticket ticket = requireTicket(id);
        assertAssignedTechnician(ticket, viewer);
        if (!TicketStatus.PROCESSING.equals(ticket.getStatus())) {
            throw BusinessException.conflict("当前工单不在处理中，不能提交完成");
        }
        LocalDateTime now = LocalDateTime.now();
        if (ticketMapper.resolve(id, now) != 1) {
            throw BusinessException.conflict("工单状态已发生变化，请刷新后重试");
        }
        String content = trimToNull(request.getNote());
        addEvent(id, viewer.getId(), "RESOLVED", content == null ? "已完成维修，请报修人验收" : content, now);
        return fillDetail(requireTicket(id));
    }

    @Transactional
    public Ticket accept(Long id, AcceptRequest request, User viewer) {
        requireRole(viewer, Roles.REPORTER, "只有报修人可以验收工单");
        Ticket ticket = requireTicket(id);
        if (!viewer.getId().equals(ticket.getReporterId())) {
            throw BusinessException.forbidden("只能验收自己提交的报修");
        }
        if (!TicketStatus.PENDING_ACCEPTANCE.equals(ticket.getStatus())) {
            throw BusinessException.conflict("当前工单不在待验收状态");
        }
        LocalDateTime now = LocalDateTime.now();
        String feedback = trimToNull(request.getComment());
        if (ticketMapper.accept(id, request.getRating(), feedback, now) != 1) {
            throw BusinessException.conflict("工单状态已发生变化，请刷新后重试");
        }
        String content = "已验收，满意度 " + request.getRating() + " 星";
        if (feedback != null) {
            content += "：" + feedback;
        }
        addEvent(id, viewer.getId(), "ACCEPTED", content, now);
        return fillDetail(requireTicket(id));
    }

    @Transactional
    public Ticket reopen(Long id, ReopenRequest request, User viewer) {
        requireRole(viewer, Roles.REPORTER, "只有报修人可以申请返工");
        Ticket ticket = requireTicket(id);
        if (!viewer.getId().equals(ticket.getReporterId())) {
            throw BusinessException.forbidden("只能验收或返工自己提交的报修");
        }
        if (!TicketStatus.PENDING_ACCEPTANCE.equals(ticket.getStatus())) {
            throw BusinessException.conflict("当前工单不在待验收状态，不能申请返工");
        }
        LocalDateTime now = LocalDateTime.now();
        if (ticketMapper.reopen(id, now) != 1) {
            throw BusinessException.conflict("工单状态已发生变化，请刷新后重试");
        }
        addEvent(id, viewer.getId(), "REOPENED", viewer.getDisplayName() + "申请返工：" + request.getReason().trim(), now);
        return fillDetail(requireTicket(id));
    }

    @Transactional
    public Ticket comment(Long id, String text, User viewer) {
        Ticket ticket = requireTicket(id);
        assertCanView(viewer, ticket);
        if (TicketStatus.CLOSED.equals(ticket.getStatus())) {
            throw BusinessException.conflict("已关闭的工单不能再追加备注");
        }
        LocalDateTime now = LocalDateTime.now();
        addEvent(id, viewer.getId(), "COMMENT", text.trim(), now);
        ticketMapper.touch(id, now);
        return fillDetail(ticket);
    }

    public Ticket requireTicket(Long id) {
        Ticket ticket = ticketMapper.findById(id);
        if (ticket == null) {
            throw BusinessException.notFound("工单不存在或已被移除");
        }
        return ticket;
    }

    public boolean canView(User viewer, Ticket ticket) {
        if (Roles.DISPATCHER.equals(viewer.getRole())) {
            return true;
        }
        if (Roles.REPORTER.equals(viewer.getRole())) {
            // 自己提交的工单，或自己的重复报修被聚合进的主工单，均可查看。
            return viewer.getId().equals(ticket.getReporterId())
                    || ticketMapper.countMergedChildrenForReporter(ticket.getId(), viewer.getId()) > 0
                    || resonanceMapper.countByTicketAndReporter(ticket.getId(), viewer.getId()) > 0;
        }
        return Roles.TECHNICIAN.equals(viewer.getRole()) && viewer.getId().equals(ticket.getAssigneeId());
    }

    public void assertCanView(User viewer, Ticket ticket) {
        if (!canView(viewer, ticket)) {
            throw BusinessException.forbidden("无权查看该工单");
        }
    }

    private void assertAssignedTechnician(Ticket ticket, User viewer) {
        if (!viewer.getId().equals(ticket.getAssigneeId())) {
            throw BusinessException.forbidden("该工单未派给你，无法更新处理记录");
        }
    }

    private void requireRole(User user, String role, String message) {
        if (!role.equals(user.getRole())) {
            throw BusinessException.forbidden(message);
        }
    }

    private void addEvent(Long ticketId, Long actorId, String type, String content, LocalDateTime when) {
        TicketEvent event = new TicketEvent();
        event.setTicketId(ticketId);
        event.setActorId(actorId);
        event.setEventType(type);
        event.setContent(content);
        event.setCreatedAt(when);
        eventMapper.insert(event);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String s = value.trim();
        return s.isEmpty() ? null : s;
    }

    private static String abbreviate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String compact = value.replaceAll("\\s+", " ").trim();
        return compact.length() <= maxLength ? compact : compact.substring(0, maxLength) + "…";
    }
}
