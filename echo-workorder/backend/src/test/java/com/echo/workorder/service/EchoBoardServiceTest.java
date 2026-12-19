package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.common.Roles;
import com.echo.workorder.common.TicketStatus;
import com.echo.workorder.dto.EchoBoardView;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.User;
import com.echo.workorder.mapper.ResonanceMapper;
import com.echo.workorder.mapper.TicketMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EchoBoardServiceTest {
    @Mock private TicketMapper ticketMapper;
    @Mock private ResonanceMapper resonanceMapper;
    @InjectMocks private EchoBoardService service;
    private User reporter;

    @BeforeEach
    void setUp() {
        reporter = new User();
        reporter.setId(6L);
        reporter.setDisplayName("许知夏");
        reporter.setRole(Roles.REPORTER);
    }

    @Test
    void boardOffersOthersOpenTicketsAndFlagsOwnAndAlreadyResonated() {
        Ticket other = new Ticket();
        other.setId(1L); other.setTicketNo("WO-0001"); other.setTitle("图书馆漏水"); other.setReporterId(2L);
        other.setStatus(TicketStatus.PENDING_DISPATCH); other.setEchoCount(1); other.setResonanceCount(2);
        other.setLocationName("图书馆三楼东侧洗手间"); other.setCategoryName("给排水故障"); other.setCategoryCode("WATER");
        other.setCreatedAt(LocalDateTime.now());
        Ticket mine = new Ticket();
        mine.setId(2L); mine.setTicketNo("WO-0002"); mine.setTitle("我的宿舍门锁"); mine.setReporterId(6L);
        mine.setStatus(TicketStatus.PROCESSING); mine.setEchoCount(0); mine.setResonanceCount(1);
        when(ticketMapper.findOpenForEchoBoard()).thenReturn(Arrays.asList(other, mine));
        when(resonanceMapper.countByTicketAndReporter(1L, 6L)).thenReturn(0L);
        when(resonanceMapper.countByTicketAndReporter(2L, 6L)).thenReturn(0L);

        EchoBoardView board = service.board(reporter);

        assertEquals(2, board.getOpenCount());
        assertEquals(3, board.getTotalResonances());
        assertEquals(1, board.getWaitingForYou());
        assertTrue(board.getTickets().get(0).isCanResonate());
        assertFalse(board.getTickets().get(0).isMine());
        assertTrue(board.getTickets().get(1).isMine());
        assertFalse(board.getTickets().get(1).isCanResonate());
        assertEquals("WO-0001", board.getTickets().get(0).getTicketNo());
        assertNotNull(board.getGeneratedAt());
    }

    @Test
    void nonReporterCannotReadThePlaza() {
        User dispatcher = new User();
        dispatcher.setId(1L); dispatcher.setRole(Roles.DISPATCHER);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.board(dispatcher));
        assertTrue(ex.getMessage().contains("报修人"));
    }
}
