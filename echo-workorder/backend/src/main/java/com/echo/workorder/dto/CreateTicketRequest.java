package com.echo.workorder.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

@Data
public class CreateTicketRequest {
    @NotBlank(message = "请填写工单标题")
    @Size(max = 120, message = "标题不能超过 120 个字")
    private String title;

    @NotBlank(message = "请填写现场描述")
    @Size(max = 2000, message = "现场描述不能超过 2000 个字")
    private String description;

    private Long locationId;

    @Size(max = 150, message = "地点说明不能超过 150 个字")
    private String locationText;

    @NotNull(message = "请选择故障类型")
    private Long categoryId;

    @NotBlank(message = "请选择紧急程度")
    private String urgency;

    private Boolean safetyFlag;

    @Size(max = 16)
    private String source;

    private Long voiceId;

    @Min(0)
    @Max(100)
    private Integer aiConfidence;

    @Size(max = 1000, message = "AI 整理依据过长")
    private String aiSignals;
}
