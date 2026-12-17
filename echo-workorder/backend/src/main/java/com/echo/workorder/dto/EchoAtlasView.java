package com.echo.workorder.dto;

import com.echo.workorder.entity.Ticket;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class EchoAtlasView {
    private String generatedAt;
    private long totalReports;
    private long totalResonances;
    private long totalMerged;
    private List<EchoSiteView> sites = new ArrayList<>();
    private List<Ticket> threads = new ArrayList<>();
}
