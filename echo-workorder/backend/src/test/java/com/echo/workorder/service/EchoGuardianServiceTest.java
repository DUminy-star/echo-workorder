package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.common.PageResult;
import com.echo.workorder.dto.EchoGuardianView;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.TicketRecheck;
import com.echo.workorder.entity.User;
import com.echo.workorder.mapper.RecheckMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EchoGuardianServiceTest {
    @Mock private TicketService ticketService;
    @Mock private RecheckMapper recheckMapper;

    private Ticket t(long id, String status, String urgency, int minutesAgo) {
        Ticket t = new Ticket(); t.setId(id); t.setTicketNo("WO-"+id); t.setTitle("测试单"+id); t.setStatus(status); t.setUrgency(urgency); t.setCreatedAt(LocalDateTime.now().minusMinutes(minutesAgo)); return t;
    }
    private TicketRecheck r(String status, boolean overdue, String followupStatus) {
        TicketRecheck r = new TicketRecheck(); r.setStatus(status); r.setOverdue(overdue); r.setFollowupTicketStatus(followupStatus); return r;
    }

    @Test
    void reportsSlaBreachesPausedAcceptanceAndRecoveryOutcomes() {
        EchoGuardianService service = new EchoGuardianService(ticketService, recheckMapper);
        User dispatcher = new User(); dispatcher.setRole("DISPATCHER"); dispatcher.setId(1L);
        when(ticketService.list(dispatcher, null, null, null, null, 1, 50)).thenReturn(PageResult.of(new ArrayList<>(Arrays.asList(
                t(2L, "PENDING_DISPATCH", "CRITICAL", 20),
                t(3L, "PROCESSING", "HIGH", 10),
                t(4L, "PENDING_ACCEPTANCE", "NORMAL", 300)
        )), 3, 1, 50));
        when(recheckMapper.queryAll()).thenReturn(new ArrayList<>(Arrays.asList(
                r("PENDING", true, null),
                r("RECOVERED", false, null),
                r("RECURRED", false, "PROCESSING")
        )));
        EchoGuardianView v = service.overview(dispatcher);
        verify(recheckMapper).ensurePlans();
        assertEquals(2, v.getTrackedCount());
        assertEquals(1, v.getSlaOverdue());
        assertEquals(1, v.getSlaOnTrack());
        assertEquals(0, v.getSlaDueSoon());
        assertEquals(1, v.getSlaPaused());
        assertEquals("OVERDUE", v.getSlaTickets().get(0).getState());
        assertEquals(2L, v.getSlaTickets().get(0).getTicketId());
        assertEquals(-5, v.getSlaTickets().get(0).getRemainingMinutes());
        assertEquals("PAUSED", v.getSlaTickets().get(2).getState());
        assertEquals(3, v.getRecheckTotal());
        assertEquals(1, v.getRecheckPendingOverdue());
        assertEquals(1, v.getRecheckRecovered());
        assertEquals(1, v.getRecheckRecurred());
        assertEquals(1, v.getRecurrenceOpen());
        assertEquals(50, v.getRecoveryRate());
        assertTrue(v.getPolicyNote().contains("待验收计时暂停"));
        assertEquals(15, EchoGuardianService.windowMinutes("CRITICAL", true));
        assertEquals(480, EchoGuardianService.windowMinutes("HIGH", false));
    }

    @Test
    void guardianIsDispatcherOnly() {
        EchoGuardianService service = new EchoGuardianService(ticketService, recheckMapper);
        User reporter = new User(); reporter.setRole("REPORTER");
        BusinessException e = assertThrows(BusinessException.class, () -> service.overview(reporter));
        assertTrue(e.getMessage().contains("面向调度员"));
        verifyNoInteractions(ticketService, recheckMapper);
    }
}
