package com.echo.workorder.dto;

import lombok.Data;

import javax.validation.constraints.Size;

@Data
public class ResolveRequest {
    @Size(max = 500, message = "完成说明不能超过 500 个字")
    private String note;
}
