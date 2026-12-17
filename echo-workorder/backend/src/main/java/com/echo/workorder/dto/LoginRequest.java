package com.echo.workorder.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Data
public class LoginRequest {
    @NotBlank(message = "请输入账号")
    @Size(max = 50, message = "账号过长")
    private String username;

    @NotBlank(message = "请输入密码")
    @Size(max = 100, message = "密码过长")
    private String password;
}
