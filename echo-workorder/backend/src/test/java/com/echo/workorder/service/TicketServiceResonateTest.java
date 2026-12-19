package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.common.Roles;
import com.echo.workorder.common.TicketStatus;
import com.echo.workorder.dto.ResonateRequest;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.TicketEvent;
import com.echo.workorder.entity.TicketResonance;
import com.echo.workorder.entity.User;
import com.echo.workorder.entity.VoiceRecord;
import com.echo.workorder.mapper.ReferenceMapper;
import com.echo.workorder.mapper.ResonanceMapper;
import com.echo.workorder.mapper.TicketEventMapper;
import com.echo.workorder.mapper.TicketMapper;
import com.echo.workorder.mapper.UserMapper;
import com.echo.workorder.mapper.VoiceRecordMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketServiceResonateTest {
    @Mock private TicketMapper ticketMapper;
    @Mock private TicketEventMapper eventMapper;
    @Mock private VoiceRecordMapper voiceMapper;
    @Mock private ReferenceMapper referenceMapper;
    @Mock private UserMapper userMapper;
    @Mock private ResonanceMapper resonanceMapper;
    @InjectMocks private TicketService service;

    private User supporter;
    private Ticket target;

    @BeforeEach
    void setUp() {
        supporter = new User();
        supporter.setId(6L);
        supporter.setDisplayName("许知夏");
        supporter.setRole(Roles.REPORTER);
        target = new Ticket();
        target.setId(1L);
        target.setTicketNo("WO-20261217-0001");
        target.setReporterId(2L);
        target.setStatus(TicketStatus.PENDING_DISPATCH);
    }

    @Test
    void voiceAndNoteBecomeResonanceWithoutCreatingANewTicket() {
        ResonateRequest request = new ResonateRequest();
        request.setNote("三楼东侧洗手间也漏水到走廊，已经有同学绕行。");
        request.setVoiceId(10L);
        VoiceRecord draft = new VoiceRecord();
        draft.setId(10L);
        draft.setTicketId(null);
        draft.setUploaderId(6L);
        draft.setKind("DRAFT");
        draft.setStatus("SUCCESS");
        when(ticketMapper.findById(1L)).thenReturn(target);
        when(resonanceMapper.countByTicketAndReporter(1L, 6L)).thenReturn(0L);
        when(voiceMapper.findById(10L)).thenReturn(draft);
        when(voiceMapper.attachToTicket(10L, 1L, 6L, "REPORT")).thenReturn(1);
        when(resonanceMapper.countByTicketId(1L)).thenReturn(1L);
        when(ticketMapper.touch(eq(1L), any(LocalDateTime.class))).thenReturn(1);
        when(eventMapper.listByTicketId(1L)).thenReturn(Collections.emptyList());
        when(voiceMapper.listByTicketId(1L)).thenReturn(Collections.emptyList());
        when(ticketMapper.findMergedChildren(1L)).thenReturn(Collections.emptyList());
        when(resonanceMapper.listByTicketId(1L)).thenReturn(Collections.emptyList());

        Ticket result = service.resonate(1L, request, supporter);

        assertNotNull(result);
        verify(ticketMapper, never()).insert(any(Ticket.class));
        verify(voiceMapper).attachToTicket(10L, 1L, 6L, "REPORT");
        ArgumentCaptor<TicketResonance> rc = ArgumentCaptor.forClass(TicketResonance.class);
        verify(resonanceMapper).insert(rc.capture());
        assertEquals(1L, rc.getValue().getTicketId());
        assertEquals(6L, rc.getValue().getReporterId());
        assertEquals(10L, rc.getValue().getVoiceId());
        assertTrue(rc.getValue().getNote().contains("绕行"));
        ArgumentCaptor<TicketEvent> ec = ArgumentCaptor.forClass(TicketEvent.class);
        verify(eventMapper).insert(ec.capture());
        assertEquals("RESONATED", ec.getValue().getEventType());
        assertTrue(ec.getValue().getContent().contains("许知夏"));
        assertTrue(ec.getValue().getContent().contains("本人报修原声"));
        assertTrue(ec.getValue().getContent().contains("累计共鸣 1 声"));
        verify(ticketMapper).touch(eq(1L), any(LocalDateTime.class));
    }

    @Test
    void ownerCannotResonateOwnTicket() {
        target.setReporterId(6L);
        when(ticketMapper.findById(1L)).thenReturn(target);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.resonate(1L, new ResonateRequest(), supporter));
        assertTrue(ex.getMessage().contains("无需重复共鸣"));
        verify(resonanceMapper, never()).insert(any(TicketResonance.class));
    }

    @Test
    void sameReporterCannotStackEmptyResonances() {
        when(ticketMapper.findById(1L)).thenReturn(target);
        when(resonanceMapper.countByTicketAndReporter(1L, 6L)).thenReturn(1L);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.resonate(1L, new ResonateRequest(), supporter));
        assertTrue(ex.getMessage().contains("已经为这条报修发过"));
        verify(resonanceMapper, never()).insert(any(TicketResonance.class));
        verify(ticketMapper, never()).touch(anyLong(), any(LocalDateTime.class));
    }
}
