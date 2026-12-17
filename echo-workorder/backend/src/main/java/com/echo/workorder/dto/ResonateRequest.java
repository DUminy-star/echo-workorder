package com.echo.workorder.dto;

import lombok.Data;

import javax.validation.constraints.Size;

@Data
public class ResonateRequest {
    /** 补充的一句现场情况，可选；为空时使用一句克制的默认共鸣。 */
    @Size(max = 200, message = "共鸣补充最多 200 个字")
    private String note;
    /** 可选：把本次尚未提交的报修草稿原声一起汇入主工单。 */
    private Long voiceId;
}
