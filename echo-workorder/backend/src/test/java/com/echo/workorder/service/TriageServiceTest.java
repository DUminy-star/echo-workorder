package com.echo.workorder.service;

import com.echo.workorder.common.Urgency;
import com.echo.workorder.dto.AiDraftView;
import com.echo.workorder.entity.FaultCategory;
import com.echo.workorder.entity.Location;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.mapper.ReferenceMapper;
import com.echo.workorder.mapper.TicketMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TriageServiceTest {
    @Mock
    private ReferenceMapper referenceMapper;
    @Mock
    private TicketMapper ticketMapper;

    private TriageService triageService;

    @BeforeEach
    void setUp() {
        triageService = new TriageService(referenceMapper, ticketMapper);
        List<FaultCategory> categories = Arrays.asList(
                category(1L, "WATER", "给排水故障", "NORMAL", "给排水",
                        "水龙头,洗手台,水管,漏水,滴水,积水,堵塞,堵住",
                        "漏水,积水,滑倒,喷水,爆管,严重漏水"),
                category(2L, "ELECTRIC", "用电照明故障", "NORMAL", "用电照明",
                        "灯,日光灯,灯管,闪烁,插座,开关,跳闸,停电,漏电,电线,不亮",
                        "漏电,冒烟,焦味,火花,烧焦,跳闸,停电"),
                category(4L, "HVAC", "空调通风故障", "NORMAL", "空调通风",
                        "空调,风扇,吊扇,制冷,不制冷,制热,热风",
                        "冒烟,焦味,强烈异响"),
                category(7L, "OTHER", "其他报修", "LOW", "综合维修", null, null)
        );
        List<Location> locations = Arrays.asList(
                location(3L, "图书馆三楼东侧洗手间", "图书馆三楼,图书馆3楼,图书馆三楼洗手间,三楼东侧洗手间"),
                location(5L, "第一教学楼203教室", "第一教学楼203,一教203,教一203"),
                location(7L, "第二教学楼305教室", "第二教学楼305,二教305"),
                location(10L, "实验楼401实验室", "实验楼401,四楼401实验室"),
                location(12L, "学生公寓3号楼一楼水房", "学生公寓3号楼一楼水房,3号楼一楼水房,三舍一楼水房")
        );
        when(referenceMapper.listCategories()).thenReturn(categories);
        when(referenceMapper.listLocations()).thenReturn(locations);
        for (FaultCategory c : categories) {
            lenient().when(referenceMapper.findCategoryByCode(c.getCode())).thenReturn(c);
        }
        lenient().when(ticketMapper.findSimilar(anyLong(), anyLong())).thenReturn(Collections.emptyList());
    }

    @Test
    void waterLeakWithSlipRiskIsClassifiedHighAndFlaggedForSafety() {
        AiDraftView draft = triageService.analyzeText(
                "图书馆三楼东侧洗手间的水管坏了，水一直流到走廊上，地面已经积水，有同学差点滑倒，非常紧急，请马上来处理。");

        assertEquals(1L, draft.getCategoryId());
        assertEquals("给排水故障", draft.getCategoryName());
        assertEquals(3L, draft.getLocationId());
        assertEquals(Urgency.HIGH, draft.getUrgency());
        assertTrue(draft.getSafetyFlag());
        assertFalse(draft.getNeedsManualReview());
        assertEquals(95, draft.getConfidence());
        assertEquals("图书馆三楼东侧洗手间 · 给排水故障", draft.getTitle());
        assertTrue(draft.getSignals().stream().anyMatch(s -> s.contains("安全提醒")));
        assertNotNull(draft.getCareTips());
    }

    @Test
    void electricSmokeIsCriticalAndLocatedByAlias() {
        AiDraftView draft = triageService.analyzeText(
                "实验楼401实验室的插座冒烟了，还有一股焦味，请马上来处理。");

        assertEquals(2L, draft.getCategoryId());
        assertEquals(10L, draft.getLocationId());
        assertEquals(Urgency.CRITICAL, draft.getUrgency());
        assertTrue(draft.getSafetyFlag());
        assertTrue(draft.getSignals().stream().anyMatch(s -> s.contains("安全升级")));
    }

    @Test
    void ordinaryFlickeringLampIsNormalWithoutSafetyFlag() {
        AiDraftView draft = triageService.analyzeText(
                "第一教学楼203教室靠窗的两盏灯一直闪，晚自习的时候有点晃眼，其他灯正常。");

        assertEquals(2L, draft.getCategoryId());
        assertEquals(5L, draft.getLocationId());
        assertEquals(Urgency.NORMAL, draft.getUrgency());
        assertFalse(draft.getSafetyFlag());
        assertFalse(draft.getSignals().stream().anyMatch(s -> s.contains("安全")));
    }

    @Test
    void acNotCoolingPlusExamUrgencyIsHighByWordChoice() {
        AiDraftView draft = triageService.analyzeText(
                "第二教学楼305教室的空调不制冷，吹出来的都是热风，下午还有考试，麻烦师傅尽快来看一下。");

        assertEquals(4L, draft.getCategoryId());
        assertEquals(7L, draft.getLocationId());
        assertEquals(Urgency.HIGH, draft.getUrgency());
        assertFalse(draft.getSafetyFlag());
        assertTrue(draft.getSignals().stream().anyMatch(s -> s.contains("尽快")));
    }

    @Test
    void calmSmallLeakLowersUrgencyWhenThereIsNoRiskWord() {
        AiDraftView draft = triageService.analyzeText(
                "学生公寓3号楼一楼水房的热水龙头关不紧，一直在滴水，不急着修，有空再来。");

        assertEquals(1L, draft.getCategoryId());
        assertEquals(12L, draft.getLocationId());
        assertEquals(Urgency.LOW, draft.getUrgency());
        assertFalse(draft.getSafetyFlag());
        assertTrue(draft.getSignals().stream().anyMatch(s -> s.contains("不急")));
    }

    @Test
    void unknownDescriptionFallsBackToOtherAndNeedsManualReview() {
        AiDraftView draft = triageService.analyzeText("东西坏了，麻烦来看一下。");

        assertEquals(7L, draft.getCategoryId());
        assertNull(draft.getLocationId());
        assertEquals(Urgency.LOW, draft.getUrgency());
        assertTrue(draft.getNeedsManualReview());
        assertTrue(draft.getTitle().startsWith("现场报修："));
        assertTrue(draft.getSignals().stream().anyMatch(s -> s.contains("未识别到标准地点")));
    }

    @Test
    void similarActiveTicketProducesHintButDoesNotBlockSubmission() {
        Ticket existing = new Ticket();
        existing.setId(1L);
        existing.setTicketNo("WO-20261217-0001");
        when(ticketMapper.findSimilar(1L, 3L)).thenReturn(Collections.singletonList(existing));

        AiDraftView draft = triageService.analyzeText("图书馆三楼东侧洗手间漏水，地面积水。");

        assertEquals(1, draft.getDuplicateCount());
        assertNotNull(draft.getDuplicateHint());
        assertTrue(draft.getDuplicateHint().contains("48 小时内已有 1 条"));
    }

    private static FaultCategory category(Long id, String code, String name, String urgency, String skill,
                                          String keywords, String risks) {
        FaultCategory c = new FaultCategory();
        c.setId(id);
        c.setCode(code);
        c.setName(name);
        c.setDefaultUrgency(urgency);
        c.setRequiredSkill(skill);
        c.setKeywords(keywords);
        c.setRiskKeywords(risks);
        c.setSafetyTip("测试安全提示：" + name);
        c.setActive(true);
        return c;
    }

    private static Location location(Long id, String fullName, String aliases) {
        Location l = new Location();
        l.setId(id);
        l.setFullName(fullName);
        l.setAliases(aliases);
        l.setActive(true);
        return l;
    }
}
