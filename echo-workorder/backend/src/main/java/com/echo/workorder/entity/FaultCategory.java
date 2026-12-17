package com.echo.workorder.entity;

import lombok.Data;

@Data
public class FaultCategory {
    private Long id;
    private String code;
    private String name;
    private String description;
    private String defaultUrgency;
    private String requiredSkill;
    private String keywords;
    private String riskKeywords;
    private String safetyTip;
    private Boolean active;
}
