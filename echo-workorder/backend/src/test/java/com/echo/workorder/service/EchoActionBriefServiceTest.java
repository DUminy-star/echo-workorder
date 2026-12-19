package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.dto.EchoActionBriefView;
import com.echo.workorder.dto.SimilarCaseView;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.TicketEvent;
import com.echo.workorder.entity.TicketResonance;
import com.echo.workorder.entity.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EchoActionBriefServiceTest {
    @Mock private TicketService ticketService;

    private User user(long id, String role) {
        User u = new User(); u.setId(id); u.setRole(role); u.setDisplayName("测试用户"); return u;
    }

    private TicketEvent event(String type, String actor, String content) {
        TicketEvent e = new TicketEvent(); e.setEventType(type); e.setActorName(actor); e.setContent(content); return e;
    }

    @Test
    void fusesCurrentCluesWithVerbatimHistoryAndResponsePromises() {
        EchoActionBriefService service = new EchoActionBriefService(ticketService);
        Ticket t = new Ticket();
        t.setId(1L); t.setTicketNo("WO-1"); t.setTitle("图书馆 · 给排水故障"); t.setCategoryCode("WATER"); t.setCategoryName("给排水故障");
        t.setCategoryRequiredSkill("给排水"); t.setCategorySafetyTip("请先远离积水区域，不要赤脚涉水。"); t.setLocationName("图书馆三楼东侧洗手间");
        t.setStatus("PROCESSING"); t.setUrgency("HIGH"); t.setSafetyFlag(true); t.setSource("TEXT"); t.setReporterName("周予安");
        t.setAssigneeName("周海峰"); t.setAssigneeTitle("水电维修技师"); t.setAssigneeSkillTags("给排水,用电照明"); t.setDescription("洗手台下面一直在漏水，地面积水。");
        t.setEvents(new ArrayList<>(Arrays.asList(
                event("ASSIGNED", "林晓岚", "林晓岚将工单派给周海峰；派单备注：请带防滑牌一并处理。"),
                event("COMMENT", "林晓岚", "共鸣人说三楼走廊也积水了，到场时请一并查看东侧走廊。"))));
        Ticket child = new Ticket(); child.setTicketNo("WO-2"); child.setReporterName("周予安"); child.setSource("VOICE"); child.setDescription("水管坏了，水一直流到走廊上。");
        t.setMergedTickets(new ArrayList<>(Collections.singletonList(child)));
        TicketResonance r = new TicketResonance(); r.setId(7L); r.setReporterName("许知夏"); r.setNote("我也看到三楼地面积水，下午同学都在绕行。"); r.setVoiceId(3L); r.setVoiceDurationMs(13440);
        t.setResonances(new ArrayList<>(Collections.singletonList(r)));
        SimilarCaseView h = new SimilarCaseView(); h.setTicketNo("WO-10"); h.setTitle("学生公寓水房 · 给排水故障"); h.setLocationName("学生公寓3号楼一楼水房");
        h.setResolutionNote("水龙头已修好，已清理地面积水。"); h.setResolveMinutes(80); h.setSatisfaction(4); h.setSameLocation(false);

        EchoActionBriefView v = service.compose(t, Collections.singletonList(h));
        assertEquals("WO-1", v.getTicketNo());
        assertEquals("先止水、再防滑；别只盯漏点，也要看水流到了哪里。", v.getHeadline());
        assertTrue(v.getHeadlineSource().contains("内置"));
        assertEquals(5, v.getBeforeYouGo().size());
        assertTrue(v.getBeforeYouGo().get(0).isUrgent());
        assertEquals("请先远离积水区域，不要赤脚涉水。", v.getBeforeYouGo().get(0).getDetail());
        assertTrue(v.getBeforeYouGo().get(1).getDetail().contains("防滑警示牌"));
        assertTrue(v.getBeforeYouGo().get(1).getEvidence().contains("内置的品类提示"));
        assertTrue(v.getBeforeYouGo().stream().anyMatch(i -> "REMARK".equals(i.getKind()) && i.getDetail().contains("东侧走廊")));
        assertTrue(v.getBeforeYouGo().stream().anyMatch(i -> "REMARK".equals(i.getKind()) && i.getDetail().contains("请带防滑牌")));
        // 三段真实声音：原报修 + 并入票 + 共鸣；不改写原文，标明来源与授权原声时长。
        assertEquals(3, v.getFieldVoices().size());
        assertEquals("ORIGINAL", v.getFieldVoices().get(0).getSourceType());
        assertEquals("MERGED", v.getFieldVoices().get(1).getSourceType());
        assertTrue(v.getFieldVoices().get(1).isWithVoice());
        assertEquals("RESONATED", v.getFieldVoices().get(2).getSourceType());
        assertEquals("许知夏", v.getFieldVoices().get(2).getAuthor());
        assertEquals(13, v.getFieldVoices().get(2).getVoiceSeconds());
        // 历史处方原文可追溯，动作短句仅由原文切分。
        assertEquals(1, v.getHistoryCaseCount());
        assertEquals(80, v.getHistoricalAverageMinutes());
        assertEquals("水龙头已修好，已清理地面积水。", v.getHistoryPrescriptions().get(0).getResolutionNote());
        assertEquals(Arrays.asList("水龙头已修好", "已清理地面积水"), v.getHistoryPrescriptions().get(0).getMoves());
        assertTrue(v.getHistoryPrescriptions().get(0).getEvidence().contains("RESOLVED 完成说明原文"));
        // 两个需要被回应的声音，包含原声事实。
        assertEquals(2, v.getResponseCues().size());
        assertEquals("许知夏", v.getResponseCues().get(0).getAudience());
        assertTrue(v.getResponseCues().get(0).getAsk().contains("13 秒原声"));
        assertTrue(v.getResponseCues().get(0).getAsk().contains("回应"));
        assertEquals(9, v.getEvidenceCount());
        assertTrue(v.getReadout().contains("周海峰"));
        assertTrue(v.getReadout().contains("许知夏"));
        assertTrue(v.getReadout().contains("80 分钟"));
        assertTrue(v.getReadout().contains("不是本次用时承诺"));
        assertTrue(v.getBoundary().contains("不替代现场安全规范"));
    }

    @Test
    void electricTicketUsesOnlyExplicitPresetWhenNoHistoryOrEchoExists() {
        EchoActionBriefService service = new EchoActionBriefService(ticketService);
        Ticket t = new Ticket();
        t.setId(4L); t.setTicketNo("WO-4"); t.setTitle("教室 · 用电照明故障"); t.setCategoryCode("ELECTRIC"); t.setCategoryName("用电照明故障");
        t.setCategorySafetyTip("如发现冒烟、焦味或火花，请立即远离。"); t.setStatus("PENDING_DISPATCH"); t.setUrgency("NORMAL"); t.setSafetyFlag(false);
        t.setReporterName("某同学"); t.setDescription("教室里有一盏灯不亮。");
        EchoActionBriefView v = service.compose(t, Collections.emptyList());
        assertTrue(v.getHeadline().contains("先断电"));
        assertFalse(v.getBeforeYouGo().get(0).isUrgent());
        assertTrue(v.getBeforeYouGo().get(0).getTitle().contains("先确认环境安全"));
        assertTrue(v.getBeforeYouGo().get(0).getEvidence().contains("暂无已知风险"));
        assertTrue(v.getBeforeYouGo().get(1).getDetail().contains("验电笔"));
        assertEquals(2, v.getBeforeYouGo().size());
        assertEquals(1, v.getFieldVoices().size());
        assertTrue(v.getHistoryPrescriptions().isEmpty());
        assertEquals(0, v.getHistoricalAverageMinutes());
        assertTrue(v.getResponseCues().isEmpty());
        assertTrue(v.getReadout().contains("暂无同类已闭环历史案例"));
        assertEquals(1, v.getEvidenceCount());
    }

    @Test
    void dispatcherDelegatesThroughAuthorizedDetailButReporterIsForbidden() {
        EchoActionBriefService service = new EchoActionBriefService(ticketService);
        User reporter = user(2L, "REPORTER");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.get(1L, reporter));
        assertTrue(ex.getMessage().contains("不向报修人展示"));
        verifyNoInteractions(ticketService);

        User dispatcher = user(3L, "DISPATCHER");
        Ticket t = new Ticket(); t.setId(1L); t.setTicketNo("WO-1"); t.setCategoryCode("OTHER"); t.setCategoryName("其他报修"); t.setDescription("未知现象"); t.setUrgency("LOW");
        when(ticketService.detail(1L, dispatcher)).thenReturn(t);
        when(ticketService.similarCases(1L, dispatcher)).thenReturn(Collections.emptyList());
        EchoActionBriefView v = service.get(1L, dispatcher);
        assertEquals("WO-1", v.getTicketNo());
        assertTrue(v.getHeadline().contains("先问清"));
        verify(ticketService).detail(1L, dispatcher);
        verify(ticketService).similarCases(1L, dispatcher);
    }
}
