package com.echo.workorder.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class VoiceRecord {
    private Long id;
    private Long ticketId;
    private Long uploaderId;
    private String kind;
    private String originalName;
    @JsonIgnore
    private String storedName;
    private String mimeType;
    private Long sizeBytes;
    private Integer durationMs;
    private String transcript;
    private String status;
    private LocalDateTime createdAt;
    private String uploaderName;
    // 仅用于当次语音识别结果回传，不落库
    private Long elapsedMs;
    private String engine;
}
