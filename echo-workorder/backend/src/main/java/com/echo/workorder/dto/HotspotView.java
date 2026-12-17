package com.echo.workorder.dto;

import lombok.Data;

@Data
public class HotspotView {
    private Long locationId;
    private Long categoryId;
    private String locationName;
    private String categoryName;
    /** 同地点同类别的独立主工单数（不含已并单的子票） */
    private long threadCount;
    /** 主工单数 + 已并入的回声票数，即报告份数口径（同一账号重复提交仍计为多次报告） */
    private long reportCount;
    /** v1.2：同一主工单收到的“我也遇到了”共鸣声数 */
    private long resonanceCount;
}
