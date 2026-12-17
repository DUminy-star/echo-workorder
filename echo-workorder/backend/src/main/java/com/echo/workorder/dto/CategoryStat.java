package com.echo.workorder.dto;

import lombok.Data;

@Data
public class CategoryStat {
    private Long categoryId;
    private String categoryName;
    private String categoryCode;
    private long count;
    private long openCount;
}
