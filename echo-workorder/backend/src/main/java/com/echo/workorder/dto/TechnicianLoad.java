package com.echo.workorder.dto;

import lombok.Data;

@Data
public class TechnicianLoad {
    private Long userId;
    private String displayName;
    private String title;
    private String skillTags;
    private long activeCount;
    private long urgentActiveCount;
    private long resolvedTotal;
    private Double avgResolveMinutes;
}
