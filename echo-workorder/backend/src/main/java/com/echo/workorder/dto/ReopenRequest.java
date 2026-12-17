package com.echo.workorder.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Data
public class ReopenRequest {
    @NotBlank(message = "请说明需要返工的原因")
    @Size(max = 500, message = "返工原因不能超过 500 个字")
    private String reason;
}
