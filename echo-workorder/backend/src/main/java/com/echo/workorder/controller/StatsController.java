package com.echo.workorder.controller;

import com.echo.workorder.common.ApiResponse;
import com.echo.workorder.common.BusinessException;
import com.echo.workorder.common.Roles;
import com.echo.workorder.common.UserContext;
import com.echo.workorder.dto.OverviewStats;
import com.echo.workorder.dto.HandoverBrief;
import com.echo.workorder.dto.EchoAtlasView;
import com.echo.workorder.entity.User;
import com.echo.workorder.service.StatsService;
import com.echo.workorder.service.HandoverService;
import com.echo.workorder.service.EchoAtlasService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {
    private final StatsService statsService;
    private final HandoverService handoverService;
    private final EchoAtlasService echoAtlasService;

    @GetMapping("/overview")
    public ApiResponse<OverviewStats> overview() {
        return ApiResponse.ok(statsService.overview(UserContext.get()));
    }

    @GetMapping("/insights")
    public ApiResponse<Map<String, Object>> insights() {
        User viewer = UserContext.get();
        if (!Roles.DISPATCHER.equals(viewer.getRole())) {
            throw BusinessException.forbidden("只有调度员可以查看运行分析");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("overview", statsService.overview(viewer));
        data.put("categories", statsService.categoryStats(viewer));
        data.put("trend", statsService.sevenDayTrend(viewer));
        data.put("technicians", statsService.technicianLoads());
        return ApiResponse.ok(data);
    }

    /** v1.1 值班交接简报：由真实统计、重点工单、重复回声热点和团队负载按规则汇总。 */
    @GetMapping("/handover")
    public ApiResponse<HandoverBrief> handover() {
        User viewer = UserContext.get();
        if (!Roles.DISPATCHER.equals(viewer.getRole())) {
            throw BusinessException.forbidden("只有调度员可以生成值班交接简报");
        }
        return ApiResponse.ok(handoverService.build(viewer));
    }

    /** v1.2 回声星图：真实报告、并单与共鸣构成的可探索校园声场。 */
    @GetMapping("/atlas")
    public ApiResponse<EchoAtlasView> atlas() {
        return ApiResponse.ok(echoAtlasService.build(UserContext.get()));
    }
}
