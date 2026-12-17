package com.echo.workorder.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** v1.6 回声复诊：追认一次“真的好了吗”，让闭环从终点变成持续守护的起点。 */
@Data
public class TicketRecheck {
    private Long id;
    private Long ticketId;
    private Long reporterId;
    private LocalDateTime dueAt;
    private String status; // PENDING / RECOVERED / RECURRED
    private String note;
    private LocalDateTime createdAt;
    private LocalDateTime respondedAt;
    private Long followupTicketId;

    // 联表展示字段
    private String ticketNo;
    private String title;
    private String categoryName;
    private String locationName;
    private String urgency;
    private Integer satisfaction;
    private String feedback;
    private String assigneeName;
    private String reporterName;
    private String followupTicketNo;
    private String followupTicketStatus;
    private Boolean overdue;
}
