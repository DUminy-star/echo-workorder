package com.echo.workorder.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** v1.2 共鸣回声：另一位报修人用一句话或一段原声为主工单“作证”，无需再建重复票。 */
@Data
public class TicketResonance {
    private Long id;
    private Long ticketId;
    private Long reporterId;
    private String note;
    private Long voiceId;
    private LocalDateTime createdAt;

    // 联表只读字段
    private String reporterName;
    private String reporterTitle;
    private Integer voiceDurationMs;
    private String voiceTranscript;
}
