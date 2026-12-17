package com.echo.workorder.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class AiDraftView {
    private Long voiceId;
    private String transcript;
    private String title;
    private String description;
    private Long locationId;
    private String locationName;
    private String locationText;
    private Long categoryId;
    private String categoryName;
    private String urgency;
    private Boolean safetyFlag;
    private Integer confidence;
    private List<String> signals = new ArrayList<>();
    private Boolean needsManualReview;
    private String careTips;
    private Integer durationMs;
    private Long elapsedMs;
    private String asrEngine;
    private Integer duplicateCount;
    private String duplicateHint;
    private List<EchoCandidateView> similarTickets = new ArrayList<>();
}
