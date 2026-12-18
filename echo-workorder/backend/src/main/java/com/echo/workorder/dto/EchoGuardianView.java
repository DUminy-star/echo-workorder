package com.echo.workorder.dto;

import com.echo.workorder.entity.TicketRecheck;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** v1.6 回声值守台：服务承诺（别人有的 SLA） + 修复后复诊与复发守护（别人没有的）。 */
@Data
public class EchoGuardianView {
    private LocalDateTime generatedAt;
    private int trackedCount;
    private int slaOnTrack;
    private int slaDueSoon;
    private int slaOverdue;
    private int slaPaused;
    private int recheckTotal;
    private int recheckPending;
    private int recheckPendingOverdue;
    private int recheckRecovered;
    private int recheckRecurred;
    private int recoveryRate;
    private int recurrenceOpen;
    private List<SlaTicket> slaTickets = new ArrayList<>();
    private List<TicketRecheck> rechecks = new ArrayList<>();
    private String policyNote;

    @Data
    public static class SlaTicket {
        private Long ticketId;
        private String ticketNo;
        private String title;
        private String urgency;
        private String status;
        private String assigneeName;
        private String locationName;
        private String phase;
        private LocalDateTime dueAt;
        private long remainingMinutes;
        private String state; // OVERDUE / DUE_SOON / ON_TRACK / PAUSED
        private int windowMinutes;
    }
}
