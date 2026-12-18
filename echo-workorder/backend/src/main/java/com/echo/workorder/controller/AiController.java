package com.echo.workorder.controller;

import com.echo.workorder.common.ApiResponse;
import com.echo.workorder.common.BusinessException;
import com.echo.workorder.common.Roles;
import com.echo.workorder.common.UserContext;
import com.echo.workorder.dto.AiDraftView;
import com.echo.workorder.dto.AnalyzeTextRequest;
import com.echo.workorder.dto.EchoInterviewRequest;
import com.echo.workorder.dto.EchoInterviewView;
import com.echo.workorder.entity.User;
import com.echo.workorder.entity.VoiceRecord;
import com.echo.workorder.service.TriageService;
import com.echo.workorder.service.VoiceService;
import com.echo.workorder.service.EchoInterviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {
    private final VoiceService voiceService;
    private final TriageService triageService;
    private final EchoInterviewService echoInterviewService;

    @PostMapping("/analyze-voice")
    public ApiResponse<AiDraftView> analyzeVoice(@RequestParam("file") MultipartFile file) {
        User viewer = UserContext.get();
        if (Roles.DISPATCHER.equals(viewer.getRole())) {
            throw BusinessException.forbidden("调度员请使用工单备注；语音报修与维修进展由对应角色使用");
        }
        VoiceRecord voice = voiceService.transcribeAndStore(file, viewer);
        return ApiResponse.ok("语音已转写并完成初步整理，请确认后提交", triageService.analyzeVoice(voice));
    }

    @PostMapping("/analyze-text")
    public ApiResponse<AiDraftView> analyzeText(@Valid @RequestBody AnalyzeTextRequest request) {
        return ApiResponse.ok(triageService.analyzeText(request.getText().trim()));
    }

    /** v1.4 回声接线员：根据当前分诊缺口追问最多三轮，并返回结合回答重新整理的初稿。 */
    @PostMapping("/interview")
    public ApiResponse<EchoInterviewView> interview(@Valid @RequestBody EchoInterviewRequest request) {
        if (!Roles.REPORTER.equals(UserContext.get().getRole())) {
            throw BusinessException.forbidden("回声接线员用于报修人补全现场信息");
        }
        return ApiResponse.ok(echoInterviewService.interview(request));
    }
}
