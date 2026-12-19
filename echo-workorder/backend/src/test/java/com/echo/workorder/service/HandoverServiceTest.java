package com.echo.workorder.service;

import com.echo.workorder.common.Roles;
import com.echo.workorder.common.TicketStatus;
import com.echo.workorder.common.Urgency;
import com.echo.workorder.dto.HandoverBrief;
import com.echo.workorder.dto.HotspotView;
import com.echo.workorder.dto.OverviewStats;
import com.echo.workorder.dto.TechnicianLoad;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.User;
import com.echo.workorder.mapper.StatsMapper;
import com.echo.workorder.mapper.TicketMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HandoverServiceTest {
    @Mock
    private StatsMapper statsMapper;
    @Mock
    private TicketMapper ticketMapper;

    private HandoverService service;
    private User dispatcher;

    @BeforeEach
    void setUp() {
        service = new HandoverService(statsMapper, ticketMapper);
        dispatcher = new User();
        dispatcher.setId(1L);
        dispatcher.setRole(Roles.DISPATCHER);
        dispatcher.setDisplayName("林晓岚");
    }

    @Test
    void buildsActionableHandoverFromAggregatesAndEchoHotspot() {
        OverviewStats overview = new OverviewStats();
        overview.setTotal(15);
        overview.setPendingDispatch(3);
        overview.setProcessing(3);
        overview.setPendingAcceptance(2);
        overview.setClosed(6);
        overview.setMerged(1);
        overview.setResonances(1);
        overview.setNewToday(9);
        overview.setClosedToday(1);
        overview.setHighRiskOpen(4);
        overview.setUnassignedRisk(1);
        overview.setAvgResponseMinutes(14.3);
        overview.setAvgResolveMinutes(270.0);
        overview.setAvgSatisfaction(4.5);
        when(statsMapper.selectOverview(1L, Roles.DISPATCHER)).thenReturn(overview);

        Ticket attention = new Ticket();
        attention.setId(1L);
        attention.setTicketNo("WO-20261220-0001");
        attention.setTitle("图书馆三楼东侧洗手间 · 给排水故障");
        attention.setStatus(TicketStatus.PENDING_DISPATCH);
        attention.setUrgency(Urgency.HIGH);
        attention.setSafetyFlag(true);
        attention.setCreatedAt(LocalDateTime.now().minusMinutes(25));
        when(ticketMapper.findPriorityWatch(6)).thenReturn(Collections.singletonList(attention));

        HotspotView hotspot = new HotspotView();
        hotspot.setLocationName("图书馆三楼东侧洗手间");
        hotspot.setCategoryName("给排水故障");
        hotspot.setThreadCount(1);
        hotspot.setReportCount(2);
        hotspot.setResonanceCount(1);
        when(statsMapper.selectHotspots()).thenReturn(Collections.singletonList(hotspot));

        TechnicianLoad load = new TechnicianLoad();
        load.setDisplayName("周海峰");
        load.setTitle("水电维修技师");
        load.setActiveCount(3);
        load.setUrgentActiveCount(2);
        load.setResolvedTotal(2);
        load.setAvgResolveMinutes(100.0);
        when(statsMapper.selectTechnicianLoads()).thenReturn(Collections.singletonList(load));

        HandoverBrief brief = service.build(dispatcher);

        assertEquals("回声工单 · 值班交接简报", brief.getTitle());
        assertEquals(5, brief.getSections().size());
        String all = brief.getMarkdown();
        assertTrue(all.contains("WO-20261220-0001"));
        assertTrue(all.contains("安全风险"));
        assertTrue(all.contains("已等待 25 分钟"));
        assertTrue(all.contains("共收到 2 份报告、1 声共鸣"));
        assertTrue(all.contains("已并单 1 条"));
        assertTrue(all.contains("另有 1 声共鸣已汇入既有主工单"));
        assertTrue(all.contains("累计共鸣 1 声"));
        assertTrue(all.contains("把共鸣原声与主工单进展同步给处理人"));
        assertTrue(all.contains("以下人员当前在办不少于 3 单"));
        assertTrue(all.contains("周海峰（3 单）"));
        assertTrue(brief.getHeadline().contains("重复回声热点 1 处"));
        assertTrue(all.contains("按规则汇总"));
    }

    @Test
    void calmQueueProducesGentleDefaultAdviceWithoutInventingWork() {
        OverviewStats zero = new OverviewStats();
        when(statsMapper.selectOverview(1L, Roles.DISPATCHER)).thenReturn(zero);
        when(ticketMapper.findPriorityWatch(6)).thenReturn(Collections.emptyList());
        when(statsMapper.selectHotspots()).thenReturn(Collections.emptyList());
        when(statsMapper.selectTechnicianLoads()).thenReturn(Collections.emptyList());

        HandoverBrief brief = service.build(dispatcher);

        String all = brief.getMarkdown();
        assertTrue(all.contains("当前没有高危或紧急的未闭环工单"));
        assertTrue(all.contains("近 24 小时暂无同地点、同类别的重复报告热点"));
        assertTrue(all.contains("当前队列平稳"));
        assertTrue(all.contains("当前没有启用的维修人员账号"));
        assertTrue(all.contains("报修人平均满意度 暂无评分"));
    }
}
