package com.echo.workorder.dto;

import lombok.Data;

/** 回声星图的一个地点声源：数据全部来自真实工单与共鸣表。 */
@Data
public class EchoSiteView {
    private Long locationId;
    private String locationName;
    private String building;
    private long reportTotal;
    private long openCount;
    private long closedCount;
    private long mergedCount;
    private long resonanceCount;
}
