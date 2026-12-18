package com.echo.workorder.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 回声广场的公开在办摘要：让报修人不必先上传语音也能发现值得共鸣的工单；不暴露报修人身份与联系方式。 */
@Data
public class EchoBoardTicketView {
    private Long id;
    private String ticketNo;
    private String title;
    private String description;
    private String status;
    private String urgency;
    private String categoryName;
    private String categoryCode;
    private String locationName;
    private LocalDateTime createdAt;
    private Integer echoCount;
    private Integer resonanceCount;
    /** 当前报修人就是这张工单的原报修人。 */
    private boolean mine;
    /** 当前报修人已经为这张工单发过共鸣。 */
    private boolean resonated;
    /** 当前报修人此刻能否点击“我也遇到了”。 */
    private boolean canResonate;
}
