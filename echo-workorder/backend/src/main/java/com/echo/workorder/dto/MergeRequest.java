package com.echo.workorder.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class MergeRequest {
    @NotNull(message = "请选择要并入的主工单")
    private Long targetTicketId;
}
