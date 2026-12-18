package com.echo.workorder.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EchoInterviewTurn {
    /** 本轮回答的是哪个澄清问题：LOCATION / DETAIL / SAFETY / URGENCY。 */
    @NotBlank(message = "追问编号不能为空")
    private String questionId;

    @NotBlank(message = "请回答接线员的问题，或跳过这个问题")
    @Size(max = 300, message = "每次补充最多 300 个字")
    private String answer;
}
