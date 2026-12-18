package com.echo.workorder.controller;

import com.echo.workorder.common.UserContext;
import com.echo.workorder.service.VoiceService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/voices")
@RequiredArgsConstructor
public class VoiceController {
    private final VoiceService voiceService;

    @GetMapping("/{id}/content")
    public ResponseEntity<Resource> content(@PathVariable Long id) {
        return voiceService.content(id, UserContext.get());
    }
}
