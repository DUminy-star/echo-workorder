package com.echo.workorder.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class EchoBoardView {
    private String generatedAt;
    private long openCount;
    private long totalResonances;
    private long waitingForYou;
    private List<EchoBoardTicketView> tickets = new ArrayList<>();
}
