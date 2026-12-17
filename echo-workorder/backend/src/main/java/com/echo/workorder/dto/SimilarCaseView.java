package com.echo.workorder.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * “历史回声”：同故障类别下已经闭环的真实工单，以及最后一条完成说明，
 * 用于给现场维修人员提供可复用的处置经验。
 */
@Data
public class SimilarCaseView {
    private Long id;
    private String ticketNo;
    private String title;
    private String description;
    private String locationName;
    private Integer resolveMinutes;
    private Integer satisfaction;
    private String feedback;
    private String resolutionNote;
    private LocalDateTime closedAt;
    private Boolean sameLocation;
}
