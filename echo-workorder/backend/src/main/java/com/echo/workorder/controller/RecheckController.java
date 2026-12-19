package com.echo.workorder.controller;

import com.echo.workorder.common.ApiResponse;
import com.echo.workorder.common.UserContext;
import com.echo.workorder.dto.EchoGuardianView;
import com.echo.workorder.dto.RecheckRequest;
import com.echo.workorder.entity.TicketRecheck;
import com.echo.workorder.service.EchoGuardianService;
import com.echo.workorder.service.RecheckService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class RecheckController {
    private final RecheckService recheckService;
    private final EchoGuardianService guardianService;

    @GetMapping("/rechecks/mine")
    public ApiResponse<List<TicketRecheck>> mine() {
        return ApiResponse.ok(recheckService.mine(UserContext.get()));
    }

    @PostMapping("/tickets/{id}/recheck")
    public ApiResponse<TicketRecheck> respond(@PathVariable Long id, @Valid @RequestBody RecheckRequest request) {
        return ApiResponse.ok("RECOVERED".equals(request.getOutcome()) ? "已记录康复，感谢你让闭环更完整" : "已收到复发反馈并自动建立返修票，调度员会优先复盘", recheckService.respond(id, request, UserContext.get()));
    }

    @GetMapping("/guardian/overview")
    public ApiResponse<EchoGuardianView> guardian() {
        return ApiResponse.ok(guardianService.overview(UserContext.get()));
    }
}
