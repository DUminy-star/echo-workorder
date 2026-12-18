package com.echo.workorder.dto;

import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

@Data
public class EchoInterviewRequest {
    /** 最初的完整转写／文字描述。追问回答由 turns 单独携带，服务端按轮重放并重新分诊。 */
    @NotBlank(message = "缺少最初报修内容")
    @Size(max = 2000, message = "最初报修内容最多 2000 个字")
    private String text;

    @Valid
    @Size(max = 3, message = "回声接线员最多追问三轮")
    private List<EchoInterviewTurn> turns = new ArrayList<>();
}
