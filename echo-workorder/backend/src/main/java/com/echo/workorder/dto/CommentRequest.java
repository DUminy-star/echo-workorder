package com.echo.workorder.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Data
public class CommentRequest {
    @NotBlank(message = "请填写备注内容")
    @Size(max = 1000, message = "备注不能超过 1000 个字")
    private String content;
}
