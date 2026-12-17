package com.echo.workorder.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Data
public class AnalyzeTextRequest {
    @NotBlank(message = "请先描述现场情况")
    @Size(max = 2000, message = "描述不能超过 2000 个字")
    private String text;
}
