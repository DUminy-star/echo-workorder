package com.echo.workorder.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

@Data
public class AssignRequest {
    @NotNull(message = "请选择维修人员")
    private Long assigneeId;

    @Size(max = 500, message = "派单备注不能超过 500 个字")
    private String note;
}
