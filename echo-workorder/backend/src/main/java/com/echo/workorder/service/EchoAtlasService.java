package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.common.Roles;
import com.echo.workorder.dto.EchoAtlasView;
import com.echo.workorder.dto.EchoSiteView;
import com.echo.workorder.entity.User;
import com.echo.workorder.mapper.StatsMapper;
import com.echo.workorder.mapper.TicketMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * v1.2 回声星图：把真实报告、在办压力、并单与共鸣汇总为校园声场，
 * 只做确定性聚合与展示，不使用虚拟坐标数据或虚构热度。
 */
@Service
@RequiredArgsConstructor
public class EchoAtlasService {
    private final StatsMapper statsMapper;
    private final TicketMapper ticketMapper;
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public EchoAtlasView build(User viewer) {
        if (!Roles.DISPATCHER.equals(viewer.getRole())) {
            throw BusinessException.forbidden("只有调度员可以查看回声星图");
        }
        List<EchoSiteView> sites = statsMapper.selectEchoSites();
        EchoAtlasView atlas = new EchoAtlasView();
        atlas.setGeneratedAt(LocalDateTime.now(ZONE).format(TIME_FMT));
        atlas.setSites(sites);
        atlas.setThreads(ticketMapper.search(null, null, null, null, null, Roles.DISPATCHER, 0, 50));
        atlas.setTotalReports(sites.stream().mapToLong(EchoSiteView::getReportTotal).sum());
        atlas.setTotalResonances(sites.stream().mapToLong(EchoSiteView::getResonanceCount).sum());
        atlas.setTotalMerged(sites.stream().mapToLong(EchoSiteView::getMergedCount).sum());
        return atlas;
    }
}
