package com.echo.workorder.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class DailyTrendPoint {
    private String date;
    private String label;
    private long created;
    private long closed;
}
