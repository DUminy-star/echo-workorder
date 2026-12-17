package com.echo.workorder.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TicketEvent {
    private Long id;
    private Long ticketId;
    private Long actorId;
    private String eventType;
    private String content;
    private LocalDateTime createdAt;
    private String actorName;
    private String actorRole;
}
