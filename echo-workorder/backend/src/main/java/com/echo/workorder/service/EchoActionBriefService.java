package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.common.Roles;
import com.echo.workorder.dto.EchoActionBriefView;
import com.echo.workorder.dto.EchoActionBriefView.BriefItem;
import com.echo.workorder.dto.EchoActionBriefView.FieldVoice;
import com.echo.workorder.dto.EchoActionBriefView.HistoryPrescription;
import com.echo.workorder.dto.EchoActionBriefView.ResponseCue;
import com.echo.workorder.dto.SimilarCaseView;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.TicketEvent;
import com.echo.workorder.entity.TicketResonance;
import com.echo.workorder.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * v1.5「回声参谋」：不是替人做维修决策，而是把一张工单里散落的声音编译成到场行动卡。
 *
 * 数据来源边界：
 * 1. 处境与安全：当前工单真实 urgency / safetyFlag / categorySafetyTip / assigneeSkillTags；
 * 2. 工具：按 categoryCode 的显式内置提示（页面标注为预设，不是从历史案例编造）；
 * 3. 现场原话：当前描述、mergedTickets、resonances 原样引用，不改写、不新增姓名；
 * 4. 调度叮嘱：真实 COMMENT / ASSIGNED 派单备注；
 * 5. 历史处方：仅引用 findSimilarCases 返回的 CLOSED 真实 RESOLVED 原文并分成动作短句；
 * 6. 回应的对象：来自真实 merge / resonance 关系，提示技师在完成说明里逐条回应。
 * 全部为确定性拼装：不调用大模型，不猜根因，不承诺维修用时，不替代现场安全规程。
 */
@Service
@RequiredArgsConstructor
public class EchoActionBriefService {
    private final TicketService ticketService;

    private static final String BOUNDARY = "本卡由当前工单真实字段实时拼装：安全提示来自故障类别，工具为系统内置品类提示，历史处方逐字来自已闭环工单的完成说明。它不预测根因、不替代现场安全规范，也不承诺用时；请以现场判断为准。";

    public EchoActionBriefView get(Long id, User viewer) {
        if (!Roles.DISPATCHER.equals(viewer.getRole()) && !Roles.TECHNICIAN.equals(viewer.getRole())) {
            throw BusinessException.forbidden("回声参谋是调度员与到场维修人员的内部行动提示，不向报修人展示");
        }
        Ticket ticket = ticketService.detail(id, viewer);
        List<SimilarCaseView> history = ticketService.similarCases(id, viewer);
        return compose(ticket, history == null ? Collections.emptyList() : history);
    }

    /** 纯拼装入口，便于用真实实体进行单元测试；历史案例已由 TicketService 按权限和相似度取出。 */
    public EchoActionBriefView compose(Ticket ticket, List<SimilarCaseView> history) {
        EchoActionBriefView view = new EchoActionBriefView();
        String code = ticket.getCategoryCode() == null ? "OTHER" : ticket.getCategoryCode();
        String category = textOr(ticket.getCategoryName(), "未分类报修");
        view.setTicketId(ticket.getId());
        view.setTicketNo(ticket.getTicketNo());
        view.setTitle(ticket.getTitle());
        view.setCategoryCode(code);
        view.setCategoryName(category);
        view.setLocationName(textOr(ticket.getLocationName(), textOr(ticket.getLocationText(), "地点待确认")));
        view.setStatus(ticket.getStatus());
        view.setUrgency(ticket.getUrgency());
        view.setSafetyFlag(Boolean.TRUE.equals(ticket.getSafetyFlag()));
        view.setAssigneeName(ticket.getAssigneeName());
        view.setAssigneeTitle(ticket.getAssigneeTitle());
        view.setAssigneeSkillTags(ticket.getAssigneeSkillTags());
        view.setGeneratedAt(LocalDateTime.now());
        view.setHeadline(headline(code));
        view.setHeadlineSource("系统内置 · " + category + "到场原则");

        buildBeforeYouGo(view, ticket, code, category);
        buildFieldVoices(view, ticket);
        buildHistory(view, history);
        buildResponseCues(view, ticket);
        view.setReadout(buildReadout(view, ticket));
        int evidence = view.getFieldVoices().size() + view.getHistoryPrescriptions().size()
                + view.getResponseCues().size() + countGroundedItems(view.getBeforeYouGo());
        view.setEvidenceCount(evidence);
        view.setBoundary(BOUNDARY);
        return view;
    }

    private int countGroundedItems(List<BriefItem> items) {
        int n = 0;
        for (BriefItem item : items) {
            if ("HANDOFF".equals(item.getKind()) || "REMARK".equals(item.getKind())) n++;
        }
        return n;
    }

    private void buildBeforeYouGo(EchoActionBriefView view, Ticket ticket, String code, String category) {
        List<BriefItem> items = new ArrayList<>();
        BriefItem safety = item();
        safety.setKind("SAFETY");
        safety.setUrgent(Boolean.TRUE.equals(ticket.getSafetyFlag()) || "CRITICAL".equals(ticket.getUrgency()));
        safety.setTitle(safety.isUrgent() ? "先保人，再动手" : "到场先确认环境安全");
        safety.setDetail(textOr(ticket.getCategorySafetyTip(), "请先确认现场没有触电、滑倒、坠落或结构松脱等危险，再开始处理。"));
        safety.setEvidence(Boolean.TRUE.equals(ticket.getSafetyFlag())
                ? "工单安全标记：存在风险 · 紧急程度：" + urgencyLabel(ticket.getUrgency()) + " · 来自类别安全提示"
                : "工单安全标记：暂无已知风险 · 紧急程度：" + urgencyLabel(ticket.getUrgency()) + " · 仍请现场确认");
        items.add(safety);

        BriefItem tools = item();
        tools.setKind("TOOLS");
        tools.setTitle("建议随身带的工具与防护");
        tools.setDetail(toolsHint(code));
        tools.setEvidence("系统按「" + category + "」内置的品类提示，可按现场情况取舍");
        items.add(tools);

        if (!blank(ticket.getAssigneeName())) {
            BriefItem handoff = item();
            handoff.setKind("HANDOFF");
            handoff.setTitle("这次由 " + ticket.getAssigneeName() + " 接手");
            handoff.setDetail(textOr(ticket.getAssigneeTitle(), "维修人员") + " · 技能：" + textOr(ticket.getAssigneeSkillTags(), "待确认")
                    + " · 当前需要的是「" + textOr(ticket.getCategoryRequiredSkill(), "综合维修") + "」技能");
            handoff.setEvidence("来自真实派单记录与人员技能标签");
            items.add(handoff);
        }

        List<TicketEvent> events = ticket.getEvents() == null ? Collections.emptyList() : ticket.getEvents();
        String remark = null;
        String remarkAuthor = "调度员";
        for (TicketEvent event : events) {
            if ("ASSIGNED".equals(event.getEventType()) && event.getContent() != null && event.getContent().contains("派单备注：")) {
                String note = event.getContent().substring(event.getContent().indexOf("派单备注：") + "派单备注：".length()).trim();
                if (!note.isEmpty() && !"无".equals(note)) {
                    remark = note;
                    remarkAuthor = textOr(event.getActorName(), "调度员");
                }
            }
        }
        if (remark != null) {
            BriefItem item = item();
            item.setKind("REMARK");
            item.setTitle("派单时的叮嘱");
            item.setDetail(remark);
            item.setEvidence("时间线 · " + remarkAuthor + "的派单备注原文");
            items.add(item);
        }
        String comment = null;
        String commentAuthor = "调度员";
        for (int i = events.size() - 1; i >= 0; i--) {
            TicketEvent event = events.get(i);
            if ("COMMENT".equals(event.getEventType()) && !blank(event.getContent())) {
                comment = event.getContent().trim();
                commentAuthor = textOr(event.getActorName(), "调度员");
                break;
            }
        }
        if (comment != null) {
            BriefItem item = item();
            item.setKind("REMARK");
            item.setTitle("出发前请再看一眼的调度补充");
            item.setDetail(comment);
            item.setEvidence("时间线 · " + commentAuthor + "的最新评论原文");
            items.add(item);
        }
        view.setBeforeYouGo(items);
    }

    private void buildFieldVoices(EchoActionBriefView view, Ticket ticket) {
        List<FieldVoice> voices = new ArrayList<>();
        FieldVoice original = new FieldVoice();
        original.setSourceType("ORIGINAL");
        original.setSourceLabel("原报修");
        original.setAuthor(textOr(ticket.getReporterName(), "报修人"));
        original.setText(ticket.getDescription());
        original.setReference(ticket.getTicketNo());
        original.setWithVoice("VOICE".equals(ticket.getSource()));
        voices.add(original);
        if (ticket.getMergedTickets() != null) {
            for (Ticket child : ticket.getMergedTickets()) {
                FieldVoice echo = new FieldVoice();
                echo.setSourceType("MERGED");
                echo.setSourceLabel("并入回声");
                echo.setAuthor(textOr(child.getReporterName(), "另一位报修人"));
                echo.setText(child.getDescription());
                echo.setReference(child.getTicketNo());
                echo.setWithVoice("VOICE".equals(child.getSource()));
                if (!blank(child.getDescription()) && !child.getDescription().equals(ticket.getDescription())) voices.add(echo);
            }
        }
        if (ticket.getResonances() != null) {
            for (TicketResonance resonance : ticket.getResonances()) {
                FieldVoice echo = new FieldVoice();
                echo.setSourceType("RESONATED");
                echo.setSourceLabel("共鸣回声");
                echo.setAuthor(textOr(resonance.getReporterName(), "共鸣人"));
                echo.setText(textOr(resonance.getNote(), "用一段报修原声说：我也遇到了。"));
                echo.setReference("共鸣 #" + resonance.getId());
                echo.setWithVoice(resonance.getVoiceId() != null);
                if (resonance.getVoiceDurationMs() != null) echo.setVoiceSeconds(Math.round(resonance.getVoiceDurationMs() / 1000f));
                voices.add(echo);
            }
        }
        view.setFieldVoices(voices);
    }

    private void buildHistory(EchoActionBriefView view, List<SimilarCaseView> history) {
        List<HistoryPrescription> rows = new ArrayList<>();
        int totalMinutes = 0;
        for (SimilarCaseView source : history) {
            HistoryPrescription row = new HistoryPrescription();
            row.setTicketNo(source.getTicketNo());
            row.setTitle(source.getTitle());
            row.setLocationName(source.getLocationName());
            row.setResolutionNote(textOr(source.getResolutionNote(), "历史记录中没有结构化完成说明，请打开原单核实。"));
            List<String> moves = new ArrayList<>();
            if (!blank(source.getResolutionNote())) {
                for (String piece : source.getResolutionNote().split("[，,；;。\\n]+")) {
                    String cleaned = piece.trim();
                    if (!cleaned.isEmpty()) moves.add(cleaned);
                }
            }
            row.setMoves(moves);
            row.setResolveMinutes(source.getResolveMinutes() == null ? 0 : source.getResolveMinutes());
            row.setSatisfaction(source.getSatisfaction());
            row.setSameLocation(Boolean.TRUE.equals(source.getSameLocation()));
            row.setEvidence("已闭环工单 " + source.getTicketNo() + " · RESOLVED 完成说明原文" + (row.isSameLocation() ? " · 同地点" : " · 同类别"));
            totalMinutes += row.getResolveMinutes();
            rows.add(row);
        }
        view.setHistoryPrescriptions(rows);
        view.setHistoryCaseCount(rows.size());
        view.setHistoricalAverageMinutes(rows.isEmpty() ? 0 : Math.round((float) totalMinutes / rows.size()));
    }

    private void buildResponseCues(EchoActionBriefView view, Ticket ticket) {
        List<ResponseCue> cues = new ArrayList<>();
        if (ticket.getResonances() != null) {
            for (TicketResonance resonance : ticket.getResonances()) {
                ResponseCue cue = new ResponseCue();
                cue.setKind("RESONATED");
                cue.setAudience(textOr(resonance.getReporterName(), "共鸣人"));
                cue.setQuote(textOr(resonance.getNote(), "我也遇到了，并附上一段报修原声。"));
                String ask = "完成后请在完成说明里回应 " + cue.getAudience() + " 补充的现场情况，别让这一声只被听见、没被回答。";
                if (resonance.getVoiceId() != null) {
                    Integer sec = resonance.getVoiceDurationMs() == null ? null : Math.round(resonance.getVoiceDurationMs() / 1000f);
                    ask += sec == null ? "对方的原声也已并入现场语音。" : "对方还附了 " + sec + " 秒原声，已并入现场语音。";
                }
                cue.setAsk(ask);
                cue.setEvidence("真实共鸣 #" + resonance.getId() + " · 原报修人仍保留验收权");
                cues.add(cue);
            }
        }
        if (ticket.getMergedTickets() != null) {
            for (Ticket child : ticket.getMergedTickets()) {
                ResponseCue cue = new ResponseCue();
                cue.setKind("MERGED");
                cue.setAudience(textOr(child.getReporterName(), "并入票报修人"));
                cue.setQuote(child.getDescription());
                cue.setAsk("这位报修人的原始描述与原声已经汇入主工单；你的完成说明与验收结果，会同样呈现在这张主工单上。");
                cue.setEvidence("并入回声 " + child.getTicketNo() + " · 主工单验收与完成记录");
                cues.add(cue);
            }
        }
        view.setResponseCues(cues);
    }

    private String buildReadout(EchoActionBriefView view, Ticket ticket) {
        StringBuilder s = new StringBuilder();
        s.append("这是「").append(view.getCategoryName()).append("」工单，紧急程度「").append(urgencyLabel(ticket.getUrgency())).append("」");
        s.append(Boolean.TRUE.equals(ticket.getSafetyFlag()) ? "，并已标记安全风险。" : "，暂无已知安全风险标记，到场仍要先确认环境。");
        if (!blank(ticket.getAssigneeName())) s.append("由 ").append(ticket.getAssigneeName()).append(" 负责。");
        s.append("出发前先读安全提示并带上品类工具。");
        if (view.getFieldVoices().size() > 1) {
            s.append("现场不止一种声音，请把 ").append(view.getFieldVoices().size()).append(" 条真实描述与补充都听到。");
        }
        if (!view.getResponseCues().isEmpty()) {
            s.append("完成后，记得在说明里回应 ");
            int n = Math.min(2, view.getResponseCues().size());
            for (int i = 0; i < n; i++) {
                if (i > 0) s.append("、");
                s.append(view.getResponseCues().get(i).getAudience());
            }
            s.append(view.getResponseCues().size() > 2 ? " 等人的补充。" : " 的补充。");
        }
        if (view.getHistoryCaseCount() > 0) {
            s.append("已找到 ").append(view.getHistoryCaseCount()).append(" 条同类闭环回声，历史平均处理 ").append(view.getHistoricalAverageMinutes()).append(" 分钟，只能作参考，不是本次用时承诺。");
        } else {
            s.append("暂无同类已闭环历史案例，请按现场情况和安全规范判断。");
        }
        return s.toString();
    }

    private BriefItem item() { return new BriefItem(); }

    private String headline(String code) {
        switch (code) {
            case "WATER": return "先止水、再防滑；别只盯漏点，也要看水流到了哪里。";
            case "ELECTRIC": return "先断电、再验电；有焦味、冒烟或火花时先撤离再处置。";
            case "DOOR": return "先看部件是否松脱、有没有碎玻璃，再决定怎么开、怎么修。";
            case "HVAC": return "先停机、再排查；别让异常设备继续带电运转。";
            case "NETWORK": return "先问清影响范围，再沿供电、线路、终端逐段排查。";
            case "FACILITY": return "先围挡、再处置，别让松动或破损的部位继续伤人。";
            default: return "先问清地点、现象和危险源，再决定带什么、怎么修。";
        }
    }

    private String toolsHint(String code) {
        switch (code) {
            case "WATER": return "防滑警示牌、手套与防滑鞋、吸水拖把或水桶、管钳／扳手、生料带与备用接头；先判断是否要关闭附近阀门。";
            case "ELECTRIC": return "验电笔、绝缘手套、螺丝刀、备用灯管／驱动或插座面板；怀疑带电或闻到焦味时，先停止靠近并由具备资质的人员处理。";
            case "DOOR": return "螺丝刀、润滑剂、备用锁芯／合页／把手与垫片；先确认有没有松动玻璃或会坠落的部件。";
            case "HVAC": return "螺丝刀、滤网、测温／测风工具、绝缘手套；先确认设备已停机断电，再查遥控设置、电源、滤网与出风。";
            case "NETWORK": return "网线、网线测试仪、遥控器与电池、设备电源检查；先确认是单个终端、单间还是整层，不随意拔插他人设备。";
            case "FACILITY": return "警示围挡、螺丝刀、手电、修补或加固材料；先判断松动部位是否可能继续脱落，必要时先隔离再报告。";
            default: return "基础工具箱与警示牌；先向报修人确认地点、现象和危险源，不贸然处理不熟悉或带电、漏水的设备。";
        }
    }

    private String urgencyLabel(String urgency) {
        if ("CRITICAL".equals(urgency)) return "紧急";
        if ("HIGH".equals(urgency)) return "高";
        if ("LOW".equals(urgency)) return "低";
        return "普通";
    }

    private boolean blank(String value) { return value == null || value.trim().isEmpty(); }

    private String textOr(String value, String fallback) { return blank(value) ? fallback : value.trim(); }
}
