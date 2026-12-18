package com.echo.workorder.service;

import com.echo.workorder.dto.CategoryStat;
import com.echo.workorder.dto.DailyCount;
import com.echo.workorder.dto.DailyTrendPoint;
import com.echo.workorder.dto.OverviewStats;
import com.echo.workorder.dto.TechnicianLoad;
import com.echo.workorder.entity.User;
import com.echo.workorder.mapper.StatsMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StatsService {
    private final StatsMapper statsMapper;
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    public OverviewStats overview(User viewer) {
        return statsMapper.selectOverview(viewer.getId(), viewer.getRole());
    }

    public List<CategoryStat> categoryStats(User viewer) {
        return statsMapper.selectCategoryStats(viewer.getId(), viewer.getRole());
    }

    public List<DailyTrendPoint> sevenDayTrend(User viewer) {
        LocalDate today = LocalDate.now(ZONE);
        LocalDate start = today.minusDays(6);
        List<DailyCount> created = statsMapper.selectCreatedByDay(start.toString(), viewer.getId(), viewer.getRole());
        List<DailyCount> closed = statsMapper.selectClosedByDay(start.toString(), viewer.getId(), viewer.getRole());
        Map<String, Long> createdMap = new HashMap<>();
        Map<String, Long> closedMap = new HashMap<>();
        for (DailyCount c : created) {
            createdMap.put(c.getDate(), c.getCount());
        }
        for (DailyCount c : closed) {
            closedMap.put(c.getDate(), c.getCount());
        }
        List<DailyTrendPoint> points = new ArrayList<>();
        DateTimeFormatter labelFmt = DateTimeFormatter.ofPattern("M/d");
        for (int i = 0; i < 7; i++) {
            LocalDate d = start.plusDays(i);
            String key = d.toString();
            points.add(new DailyTrendPoint(key, d.format(labelFmt),
                    createdMap.getOrDefault(key, 0L), closedMap.getOrDefault(key, 0L)));
        }
        return points;
    }

    public List<TechnicianLoad> technicianLoads() {
        return statsMapper.selectTechnicianLoads();
    }
}
