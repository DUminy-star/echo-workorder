package com.echo.workorder.entity;

import lombok.Data;

@Data
public class Location {
    private Long id;
    private String building;
    private String floorLabel;
    private String areaName;
    private String fullName;
    private String aliases;
    private Boolean active;
}
