package com.echo.workorder.service;

import com.echo.workorder.common.TicketStatus;
import com.echo.workorder.dto.HandoverBrief;
import com.echo.workorder.dto.HandoverSection;
import com.echo.workorder.dto.HotspotView;
import com.echo.workorder.dto.OverviewStats;
import com.echo.workorder.dto.TechnicianLoad;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.User;
import com.echo.workorder.mapper.StatsMapper;
import com.echo.workorder.mapper.TicketMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * v1.1 “回声交接”：将真实统计、未闭环重点、重复回声热点与团队负载，
 * 通过透明、可复算的业务规则生成一段可直接交接的值班简报。
 * 这是对业务数据的确定性汇总，不调用大模型，也不编造任何未入库的数据。
 */
@Service
@RequiredArgsConstructor
public class HandoverService {
    private final StatsMapper statsMapper;
    private final TicketMapper ticketMapper;
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public HandoverBrief build(User viewer) {
        LocalDateTime now = LocalDateTime.now(ZONE);
        OverviewStats overview = statsMapper.selectOverview(viewer.getId(), viewer.getRole());
        List<Ticket> watch = ticketMapper.findPriorityWatch(6);
        List<HotspotView> hotspots = statsMapper.selectHotspots();
        List<TechnicianLoad> loads = statsMapper.selectTechnicianLoads();
        List<HandoverSection> sections = new ArrayList<>();

        // 一、优先关注：列出高危／紧急且尚未闭环的工单，按待派单 → 处理中 → 待验收排序。
        List<String> focus = new ArrayList<>();
        if (watch.isEmpty()) {
            focus.add("当前没有高危或紧急的未闭环工单，保持常规巡检与响应。");
        } else {
            for (Ticket t : watch) {
                String who = t.getAssigneeName() == null ? "尚未派单" : t.getAssigneeName() + "负责";
                long waited = Math.max(0, Duration.between(t.getCreatedAt(), now).toMinutes());
                focus.add(urgencyText(t.getUrgency()) + (Boolean.TRUE.equals(t.getSafetyFlag()) ? "｜安全风险" : "")
                        + "｜" + t.getTicketNo() + "「" + t.getTitle() + "」：" + statusText(t.getStatus())
                        + "，" + who + "，已等待 " + durationText(waited) + "。");
            }
        }
        sections.add(new HandoverSection("一、优先关注", focus));

        // 二、今日运行回声：全部来自实时聚合，说明总量、闭环、并单与满意度。
        List<String> pulse = new ArrayList<>();
        pulse.add("今日新增 " + overview.getNewToday() + " 单，今日闭环 " + overview.getClosedToday()
                + " 单；累计受理 " + overview.getTotal() + " 单，其中已闭环 " + overview.getClosed()
                + " 单、已并单 " + overview.getMerged() + " 条。");
        if (overview.getResonances() > 0) {
            pulse.add("另有 " + overview.getResonances() + " 声共鸣已汇入既有主工单，它们没有新建重复票，却同样值得被回应。");
        }
        pulse.add("当前待派单 " + overview.getPendingDispatch() + " 单（高危／紧急 " + overview.getUnassignedRisk()
                + " 单），处理中 " + overview.getProcessing() + " 单，待验收 " + overview.getPendingAcceptance() + " 单。");
        pulse.add("平均派单响应 " + minutesText(overview.getAvgResponseMinutes()) + "，平均维修用时 "
                + minutesText(overview.getAvgResolveMinutes()) + "，报修人平均满意度 "
                + (overview.getAvgSatisfaction() == null ? "暂无评分" : overview.getAvgSatisfaction() + " / 5 星")
                + "。");
        sections.add(new HandoverSection("二、今日运行回声", pulse));

        // 三、重复回声热点：近 24 小时同地点同类别的报告聚合（含已并单回声票）。
        List<String> hotItems = new ArrayList<>();
        if (hotspots.isEmpty()) {
            hotItems.add("近 24 小时暂无同地点、同类别的重复报告热点。");
        } else {
            for (HotspotView h : hotspots) {
                hotItems.add(h.getLocationName() + " · " + h.getCategoryName() + "：共收到 " + h.getReportCount()
                        + " 份报告" + (h.getResonanceCount() > 0 ? "、" + h.getResonanceCount() + " 声共鸣" : "")
                        + "，当前聚合为 " + h.getThreadCount() + " 条主工单跟踪，建议核查是否为同一根源问题。");
            }
        }
        sections.add(new HandoverSection("三、重复回声热点（近 24 小时）", hotItems));

        // 四、团队负载
        List<String> team = new ArrayList<>();
        for (TechnicianLoad tech : loads) {
            team.add(tech.getDisplayName() + "（" + tech.getTitle() + "）：在办 " + tech.getActiveCount()
                    + " 单，其中高危／紧急 " + tech.getUrgentActiveCount() + " 单；已提交完成 " + tech.getResolvedTotal()
                    + " 单，平均完成用时 " + minutesText(tech.getAvgResolveMinutes()) + "。");
        }
        if (team.isEmpty()) {
            team.add("当前没有启用的维修人员账号。");
        }
        sections.add(new HandoverSection("四、维修团队负载", team));

        // 五、交接建议：明确标注为规则生成，便于下一班照着做。
        List<String> advice = new ArrayList<>();
        if (overview.getUnassignedRisk() > 0) {
            advice.add("先打开工单调度，优先派发 " + overview.getUnassignedRisk() + " 单尚未派单的高危／紧急工单。");
        }
        if (overview.getHighRiskOpen() > 0) {
            advice.add("继续跟踪 " + overview.getHighRiskOpen() + " 单未闭环的高危／紧急工单，直到完成验收。");
        }
        if (overview.getPendingAcceptance() > 0) {
            advice.add("有 " + overview.getPendingAcceptance() + " 单待验收，请提醒对应报修人确认结果或申请返工。");
        }
        List<TechnicianLoad> busy = loads.stream().filter(t -> t.getActiveCount() >= 3).collect(Collectors.toList());
        if (!busy.isEmpty()) {
            advice.add("以下人员当前在办不少于 3 单，派单时注意均衡负载："
                    + busy.stream().map(t -> t.getDisplayName() + "（" + t.getActiveCount() + " 单）").collect(Collectors.joining("、")) + "。");
        }
        if (overview.getMerged() > 0) {
            advice.add("今日有 " + overview.getMerged() + " 条重复报修已并入主工单，请保留主工单内的原声与回声记录，验收时一并回应。");
        }
        if (overview.getResonances() > 0) {
            advice.add("主工单已收到 " + overview.getResonances() + " 声「我也遇到了」共鸣，请把共鸣原声与主工单进展同步给处理人，形成一次有回应的回声。");
        }
        if (advice.isEmpty()) {
            advice.add("当前队列平稳：无高危待派与待验收积压，保持常规值守，接收新报修后及时分诊派单。");
        }
        sections.add(new HandoverSection("五、交接建议（按规则生成）", advice));

        HandoverBrief brief = new HandoverBrief();
        brief.setTitle("回声工单 · 值班交接简报");
        brief.setGeneratedAt(now.format(TIME_FMT));
        brief.setSections(sections);
        brief.setHeadline("未闭环高危／紧急 " + overview.getHighRiskOpen() + " 单，待派单 " + overview.getPendingDispatch()
                + " 单，重复回声热点 " + hotspots.size() + " 处，待验收 " + overview.getPendingAcceptance() + " 单；累计共鸣 "
                + overview.getResonances() + " 声。");
        brief.setMarkdown(toMarkdown(brief));
        return brief;
    }

    private static String toMarkdown(HandoverBrief brief) {
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(brief.getTitle()).append("\n\n");
        sb.append("生成时间：").append(brief.getGeneratedAt()).append("\n\n");
        sb.append(brief.getHeadline()).append("\n");
        for (HandoverSection section : brief.getSections()) {
            sb.append("\n## ").append(section.getHeading()).append("\n");
            for (String item : section.getItems()) {
                sb.append("- ").append(item).append("\n");
            }
        }
        sb.append("\n> 本简报由回声工单根据数据库中的实时业务数据按规则汇总，供值班交接参考。\n");
        return sb.toString();
    }

    private static String urgencyText(String urgency) {
        if ("CRITICAL".equals(urgency)) return "紧急";
        if ("HIGH".equals(urgency)) return "高优先级";
        return "普通";
    }

    private static String statusText(String status) {
        if (TicketStatus.PENDING_DISPATCH.equals(status)) return "待派单";
        if (TicketStatus.PROCESSING.equals(status)) return "处理中";
        if (TicketStatus.PENDING_ACCEPTANCE.equals(status)) return "待验收";
        if (TicketStatus.CLOSED.equals(status)) return "已闭环";
        if (TicketStatus.MERGED.equals(status)) return "已并单";
        return status;
    }

    private static String durationText(long minutes) {
        if (minutes < 60) return minutes + " 分钟";
        long hours = minutes / 60;
        long mins = minutes % 60;
        if (hours < 24) return mins == 0 ? hours + " 小时" : hours + " 小时 " + mins + " 分钟";
        long days = hours / 24;
        return days + " 天 " + (hours % 24) + " 小时";
    }

    private static String minutesText(Number minutes) {
        if (minutes == null) return "暂无数据";
        double v = minutes.doubleValue();
        if (v < 60) return (Math.round(v * 10.0) / 10.0) + " 分钟";
        return String.format("%.1f 小时", v / 60.0);
    }
}
