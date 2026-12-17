package com.echo.workorder.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 分诊初稿中可交互的相似工单候选：足够让报修人决定“共鸣”还是“仍要单独提交”，不暴露无关隐私。 */
@Data
public class EchoCandidateView {
    private Long id;
    private String ticketNo;
    private String title;
    private String description;
    private String status;
    private String urgency;
    private LocalDateTime createdAt;
    private String locationName;
    private Long reporterId;
    private String reporterName;
    private Integer echoCount;
    private Integer resonanceCount;
}
