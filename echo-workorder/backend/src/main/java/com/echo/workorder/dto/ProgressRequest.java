package com.echo.workorder.dto;

import lombok.Data;

import javax.validation.constraints.Size;

@Data
public class ProgressRequest {
    @Size(max = 1000, message = "进展说明不能超过 1000 个字")
    private String content;

    private Long voiceId;
}
