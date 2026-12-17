package com.echo.workorder.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 值班交接简报：由真实统计、未闭环重点工单、近 24 小时重复回声热点和团队负载
 * 通过确定性规则汇总，可一键复制给下一班。
 */
@Data
public class HandoverBrief {
    private String title;
    private String generatedAt;
    private String headline;
    private List<HandoverSection> sections = new ArrayList<>();
    private String markdown;
}
