package com.echo.workorder.dto;

import lombok.Data;

@Data
public class OverviewStats {
    private long total;
    private long pendingDispatch;
    private long processing;
    private long pendingAcceptance;
    private long closed;
    private long merged;
    private long resonances;
    private long newToday;
    private long closedToday;
    private long highRiskOpen;
    private long unassignedRisk;
    private Double avgResponseMinutes;
    private Double avgResolveMinutes;
    private Double avgSatisfaction;
}
