package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.dto.RecheckRequest;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.TicketEvent;
import com.echo.workorder.entity.TicketRecheck;
import com.echo.workorder.entity.User;
import com.echo.workorder.mapper.RecheckMapper;
import com.echo.workorder.mapper.TicketEventMapper;
import com.echo.workorder.mapper.TicketMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecheckServiceTest {
    @Mock private RecheckMapper recheckMapper;
    @Mock private TicketMapper ticketMapper;
    @Mock private TicketEventMapper eventMapper;
    private RecheckService service;

    @BeforeEach
    void setUp() { service = new RecheckService(recheckMapper, ticketMapper, eventMapper); }

    private User reporter() { User u = new User(); u.setId(2L); u.setRole("REPORTER"); u.setDisplayName("周予安"); return u; }
    private Ticket closed() {
        Ticket t = new Ticket(); t.setId(1L); t.setTicketNo("WO-1"); t.setTitle("图书馆 · 给排水故障"); t.setDescription("洗手台下面漏水"); t.setReporterId(2L);
        t.setStatus("CLOSED"); t.setUrgency("NORMAL"); t.setCategoryId(1L); t.setLocationId(3L); t.setSafetyFlag(true); return t;
    }
    private RecheckRequest request(String outcome, String note) { RecheckRequest r = new RecheckRequest(); r.setOutcome(outcome); r.setNote(note); return r; }

    @Test
    void recoveredRecordsOutcomeAndGroundedEvent() {
        User u = reporter(); Ticket t = closed();
        TicketRecheck pending = new TicketRecheck(); pending.setStatus("PENDING"); pending.setTicketId(1L);
        TicketRecheck done = new TicketRecheck(); done.setStatus("RECOVERED");
        when(ticketMapper.findById(1L)).thenReturn(t);
        when(recheckMapper.findByTicketId(1L)).thenReturn(pending, done);
        when(recheckMapper.respond(eq(1L), eq(2L), eq("RECOVERED"), eq("一直没有再漏"), any(), isNull())).thenReturn(1);
        TicketRecheck result = service.respond(1L, request("RECOVERED", "一直没有再漏"), u);
        assertEquals("RECOVERED", result.getStatus());
        ArgumentCaptor<TicketEvent> events = ArgumentCaptor.forClass(TicketEvent.class);
        verify(eventMapper).insert(events.capture());
        assertEquals("RECHECK_RECOVERED", events.getValue().getEventType());
        assertTrue(events.getValue().getContent().contains("问题没有复发"));
        assertTrue(events.getValue().getContent().contains("一直没有再漏"));
        verify(ticketMapper, never()).insert(any());
        verify(ticketMapper).touch(eq(1L), any());
    }

    @Test
    void recurrenceCreatesLinkedHighPriorityTicketAndKeepsOriginalClosure() {
        User u = reporter(); Ticket original = closed();
        TicketRecheck pending = new TicketRecheck(); pending.setStatus("PENDING");
        TicketRecheck done = new TicketRecheck(); done.setStatus("RECURRED");
        when(ticketMapper.findById(1L)).thenReturn(original);
        when(recheckMapper.findByTicketId(1L)).thenReturn(pending, done);
        doAnswer(inv -> { ((Ticket) inv.getArgument(0)).setId(16L); return 1; }).when(ticketMapper).insert(any(Ticket.class));
        when(recheckMapper.respond(eq(1L), eq(2L), eq("RECURRED"), eq("走廊又开始渗水"), any(), eq(16L))).thenReturn(1);
        TicketRecheck result = service.respond(1L, request("RECURRED", "走廊又开始渗水"), u);
        assertEquals("RECURRED", result.getStatus());
        ArgumentCaptor<Ticket> ticket = ArgumentCaptor.forClass(Ticket.class);
        verify(ticketMapper).insert(ticket.capture());
        Ticket fresh = ticket.getValue();
        assertEquals(1L, fresh.getRecurrenceOfId());
        assertEquals("PENDING_DISPATCH", fresh.getStatus());
        assertEquals("HIGH", fresh.getUrgency()); // NORMAL 复发自动保底 HIGH
        assertEquals(3L, fresh.getLocationId()); assertEquals(1L, fresh.getCategoryId());
        assertTrue(fresh.getTitle().startsWith("【复发返修】"));
        assertTrue(fresh.getDescription().contains("WO-1") && fresh.getDescription().contains("走廊又开始渗水"));
        verify(ticketMapper).updateTicketNo(eq(16L), argThat(no -> no.startsWith("WO-") && no.endsWith("-0016")));
        ArgumentCaptor<TicketEvent> events = ArgumentCaptor.forClass(TicketEvent.class);
        verify(eventMapper, times(2)).insert(events.capture());
        assertEquals("CREATED", events.getAllValues().get(0).getEventType());
        assertEquals("RECHECK_RECURRED", events.getAllValues().get(1).getEventType());
        assertTrue(events.getAllValues().get(1).getContent().contains("0016"));
        verify(ticketMapper).touch(eq(1L), any());
    }

    @Test
    void onlyOwnerCanRespondOnceAndRecurrenceNeedsNote() {
        when(ticketMapper.findById(1L)).thenReturn(closed());
        User other = reporter(); other.setId(99L);
        BusinessException notOwner = assertThrows(BusinessException.class, () -> service.respond(1L, request("RECOVERED", null), other));
        assertTrue(notOwner.getMessage().contains("原报修人本人"));
        verify(recheckMapper, never()).respond(any(), any(), any(), any(), any(), any());

        User owner = reporter();
        TicketRecheck already = new TicketRecheck(); already.setStatus("RECOVERED");
        when(recheckMapper.findByTicketId(1L)).thenReturn(already);
        BusinessException once = assertThrows(BusinessException.class, () -> service.respond(1L, request("RECOVERED", null), owner));
        assertTrue(once.getMessage().contains("已经回答过"));

        TicketRecheck pending = new TicketRecheck(); pending.setStatus("PENDING");
        when(recheckMapper.findByTicketId(1L)).thenReturn(pending);
        BusinessException blank = assertThrows(BusinessException.class, () -> service.respond(1L, request("RECURRED", "  "), owner));
        assertTrue(blank.getMessage().contains("一句话"));
        verify(ticketMapper, never()).insert(any());
    }
}
