package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.dto.AiDraftView;
import com.echo.workorder.dto.EchoInterviewRequest;
import com.echo.workorder.dto.EchoInterviewTurn;
import com.echo.workorder.dto.EchoInterviewView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EchoInterviewServiceTest {
    @Mock private TriageService triageService;
    private EchoInterviewService service;

    @BeforeEach
    void setUp() { service = new EchoInterviewService(triageService); }

    private AiDraftView draft(Long locationId, String category, boolean safety, String urgency) {
        AiDraftView d = new AiDraftView();
        d.setLocationId(locationId);
        d.setCategoryName(category);
        d.setSafetyFlag(safety);
        d.setUrgency(urgency);
        d.setSignals(new ArrayList<>());
        return d;
    }

    @Test
    void adaptsQuestionsToMissingSlotsAndStopsWhenEnoughEvidence() {
        AiDraftView vague = draft(null, "其他报修", false, "HIGH"); // 口语“尽快”已经给出紧急度，无需再问
        AiDraftView afterLocation = draft(11L, "其他报修", false, "HIGH");
        AiDraftView afterDetail = draft(11L, "用电照明故障", false, "HIGH");
        AiDraftView afterSafety = draft(11L, "用电照明故障", true, "HIGH");
        when(triageService.analyzeText(anyString())).thenReturn(vague, afterLocation, afterDetail, afterSafety);

        EchoInterviewRequest request = new EchoInterviewRequest();
        request.setText("这边出了点问题，麻烦尽快来看看。");
        EchoInterviewView first = service.interview(request);
        assertEquals("LOCATION", first.getQuestionId());
        assertFalse(first.isComplete());
        assertEquals(0, first.getRound());

        EchoInterviewRequest second = new EchoInterviewRequest();
        second.setText(request.getText());
        second.setTurns(new ArrayList<>(Collections.singletonList(new EchoInterviewTurn("LOCATION", "在实验楼二楼走廊"))));
        EchoInterviewView q2 = service.interview(second);
        assertEquals("DETAIL", q2.getQuestionId());
        assertEquals(1, q2.getRound());
        verify(triageService).analyzeText(argThat(s -> s.contains("这边出了点问题") && s.contains("补充 1：在实验楼二楼走廊")));

        EchoInterviewRequest third = new EchoInterviewRequest();
        third.setText(request.getText());
        third.setTurns(new ArrayList<>(Arrays.asList(
                new EchoInterviewTurn("LOCATION", "在实验楼二楼走廊"),
                new EchoInterviewTurn("DETAIL", "走廊的灯一直闪，还有一点焦味"))));
        EchoInterviewView q3 = service.interview(third);
        assertEquals("SAFETY", q3.getQuestionId());
        assertEquals(2, q3.getRound());

        EchoInterviewRequest fourth = new EchoInterviewRequest();
        fourth.setText(request.getText());
        fourth.setTurns(new ArrayList<>(Arrays.asList(
                new EchoInterviewTurn("LOCATION", "在实验楼二楼走廊"),
                new EchoInterviewTurn("DETAIL", "走廊的灯一直闪，还有一点焦味"),
                new EchoInterviewTurn("SAFETY", "没有冒烟或触电，只是灯在闪"))));
        EchoInterviewView done = service.interview(fourth);
        assertTrue(done.isComplete());
        assertNull(done.getQuestionId());
        assertEquals(3, done.getRound());
        assertTrue(done.getClosing().contains("补全完成"));
    }

    @Test
    void completeDraftNeedsNoQuestion() {
        AiDraftView full = draft(3L, "给排水故障", true, "HIGH");
        full.setSignals(new ArrayList<>(Collections.singletonList("口语判断：出现“尽快”")));
        when(triageService.analyzeText("图书馆三楼漏水，尽快来")).thenReturn(full);
        EchoInterviewRequest request = new EchoInterviewRequest();
        request.setText("图书馆三楼漏水，尽快来");
        EchoInterviewView view = service.interview(request);
        assertTrue(view.isComplete());
        assertNull(view.getQuestionId());
        assertTrue(view.getClosing().contains("无需追问"));
        assertEquals(3, view.getMaxRounds());
    }

    @Test
    void threeRoundsCapAndDuplicateQuestionAreRespected() {
        EchoInterviewRequest duplicate = new EchoInterviewRequest();
        duplicate.setText("x");
        duplicate.setTurns(new ArrayList<>(Arrays.asList(new EchoInterviewTurn("LOCATION", "a"), new EchoInterviewTurn("LOCATION", "b"))));
        BusinessException ex = assertThrows(BusinessException.class, () -> service.interview(duplicate));
        assertTrue(ex.getMessage().contains("只需回答一次"));
        verifyNoInteractions(triageService);

        AiDraftView stillMissing = draft(null, "其他报修", false, "NORMAL");
        when(triageService.analyzeText(anyString())).thenReturn(stillMissing);
        EchoInterviewRequest capped = new EchoInterviewRequest();
        capped.setText("x");
        capped.setTurns(new ArrayList<>(Arrays.asList(
                new EchoInterviewTurn("LOCATION", "那边"), new EchoInterviewTurn("DETAIL", "东西坏了"), new EchoInterviewTurn("SAFETY", "不知道"))));
        EchoInterviewView view = service.interview(capped);
        assertTrue(view.isComplete());
        assertTrue(view.getClosing().contains("三轮追问已完成"));
    }
}
