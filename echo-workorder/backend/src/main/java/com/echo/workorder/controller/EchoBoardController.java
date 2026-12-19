package com.echo.workorder.controller;

import com.echo.workorder.common.ApiResponse;
import com.echo.workorder.common.UserContext;
import com.echo.workorder.dto.EchoBoardView;
import com.echo.workorder.service.EchoBoardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/echo-board")
@RequiredArgsConstructor
public class EchoBoardController {
    private final EchoBoardService echoBoardService;

    /** v1.3 回声广场：报修人一级入口，无需先上传语音即可发现正在办理的工单。 */
    @GetMapping
    public ApiResponse<EchoBoardView> board() {
        return ApiResponse.ok(echoBoardService.board(UserContext.get()));
    }
}
