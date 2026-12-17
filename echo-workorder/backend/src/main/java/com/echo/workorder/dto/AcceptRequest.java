package com.echo.workorder.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

@Data
public class AcceptRequest {
    @NotNull(message = "请选择满意度评分")
    @Min(value = 1, message = "评分最低为 1 星")
    @Max(value = 5, message = "评分最高为 5 星")
    private Integer rating;

    @Size(max = 500, message = "验收评价不能超过 500 个字")
    private String comment;
}
