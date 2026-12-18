package com.echo.workorder.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

@Data
public class RecheckRequest {
    /** RECOVERED：回声复诊确认已康复；RECURRED：问题又出现了，自动建立关联返修票。 */
    @NotBlank(message = "请选择复诊结果")
    @Pattern(regexp = "RECOVERED|RECURRED", message = "复诊结果只能是 RECOVERED 或 RECURRED")
    private String outcome;

    @Size(max = 500, message = "复诊补充最多 500 个字")
    private String note;
}
