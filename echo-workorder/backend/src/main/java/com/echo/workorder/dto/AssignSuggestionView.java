package com.echo.workorder.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class AssignSuggestionView {
    private Long technicianId;
    private String displayName;
    private String title;
    private List<String> skills = new ArrayList<>();
    private int activeCount;
    private int urgentCount;
    private int score;
    private boolean recommended;
    private List<String> reasons = new ArrayList<>();
}
