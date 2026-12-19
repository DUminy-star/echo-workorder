package com.echo.workorder.controller;

import com.echo.workorder.common.ApiResponse;
import com.echo.workorder.common.UserContext;
import com.echo.workorder.dto.EchoActionBriefView;
import com.echo.workorder.service.EchoActionBriefService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class EchoActionBriefController {
    private final EchoActionBriefService echoActionBriefService;

    /** v1.5 回声参谋：把一张真实工单里的多种声音编译成给到场技师的可解释行动卡。 */
    @GetMapping("/{id}/action-brief")
    public ApiResponse<EchoActionBriefView> actionBrief(@PathVariable Long id) {
        return ApiResponse.ok(echoActionBriefService.get(id, UserContext.get()));
    }
}
