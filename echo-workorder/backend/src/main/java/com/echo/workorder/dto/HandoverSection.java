package com.echo.workorder.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class HandoverSection {
    private String heading;
    private List<String> items;
}
