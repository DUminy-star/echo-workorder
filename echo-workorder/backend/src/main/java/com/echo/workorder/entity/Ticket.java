package com.echo.workorder.entity;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class Ticket {
    private Long id;
    private String ticketNo;
    private String title;
    private String description;
    private Long reporterId;
    private Long locationId;
    private String locationText;
    private Long categoryId;
    private String urgency;
    private String status;
    private Boolean safetyFlag;
    private String source;
    private Integer aiConfidence;
    private String aiSignals;
    private Long assigneeId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime assignedAt;
    private LocalDateTime resolvedAt;
    private LocalDateTime closedAt;
    private Integer satisfaction;
    private String feedback;
    private Long mergedIntoId;
    private LocalDateTime mergedAt;
    /** v1.6：由已闭环工单复诊发现复发而生成的返修票，指向原单。 */
    private Long recurrenceOfId;

    // 由 MyBatis 联表查询填充，不对应 ticket 表中的列
    private String categoryName;
    private String categoryCode;
    private String categoryRequiredSkill;
    private String categorySafetyTip;
    private String reporterName;
    private String reporterPhone;
    private String assigneeName;
    private String assigneeTitle;
    private String assigneeSkillTags;
    private String locationName;
    private String locationFullName;
    private String mergedIntoNo;
    private String mergedIntoTitle;
    private String recurrenceOfNo;
    private Integer echoCount = 0;
    private Integer resonanceCount = 0;
    private List<TicketEvent> events = new ArrayList<>();
    private List<VoiceRecord> voices = new ArrayList<>();
    /** 主工单特有：已并入本单的重复报修（回声票）。 */
    private List<Ticket> mergedTickets = new ArrayList<>();
    /** v1.2：其他报修人的共鸣回声（一句话／原声作证，不新建重复工单）。 */
    private List<TicketResonance> resonances = new ArrayList<>();
}
