package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.common.Roles;
import com.echo.workorder.config.AppProperties;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.User;
import com.echo.workorder.entity.VoiceRecord;
import com.echo.workorder.mapper.TicketMapper;
import com.echo.workorder.mapper.ResonanceMapper;
import com.echo.workorder.mapper.VoiceRecordMapper;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class VoiceService {
    private final RestTemplate aiRestTemplate;
    private final AppProperties properties;
    private final VoiceRecordMapper voiceMapper;
    private final TicketMapper ticketMapper;
    private final ResonanceMapper resonanceMapper;

    private static final Set<String> ALLOWED_EXT = new HashSet<>(Arrays.asList(
            "wav", "mp3", "m4a", "webm", "ogg", "flac", "aac", "mp4"));
    private static final long MAX_BYTES = 25L * 1024 * 1024;

    public VoiceRecord transcribeAndStore(MultipartFile file, User uploader) {
        if (file == null || file.isEmpty()) {
            throw BusinessException.badRequest("请先录制或选择一段音频");
        }
        if (file.getSize() > MAX_BYTES) {
            throw BusinessException.badRequest("音频文件过大，请控制在 25MB 以内");
        }
        String originalName = file.getOriginalFilename() == null ? "语音报修" : file.getOriginalFilename().replace("\\", "/");
        originalName = originalName.substring(originalName.lastIndexOf('/') + 1).trim();
        if (originalName.isEmpty()) {
            originalName = "语音报修";
        }
        if (originalName.length() > 180) {
            originalName = originalName.substring(originalName.length() - 180);
        }
        String ext = extensionOf(originalName);
        if (ext == null || !ALLOWED_EXT.contains(ext)) {
            ext = extensionFromMime(file.getContentType());
        }
        if (ext == null || !ALLOWED_EXT.contains(ext)) {
            throw BusinessException.badRequest("不支持的音频格式，请上传 WAV、MP3、M4A、WebM、OGG、FLAC 或 AAC");
        }
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path dir = voiceDir();
        Path target = dir.resolve(storedName).normalize();
        try (java.io.InputStream input = file.getInputStream()) {
            Files.createDirectories(dir);
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.error("Failed to save upload", e);
            throw new BusinessException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "保存音频失败，请稍后重试");
        }
        AiInferResponse infer;
        try {
            infer = callInference(target);
        } catch (BusinessException e) {
            deleteQuietly(target);
            throw e;
        }
        String transcript = infer.getText() == null ? "" : infer.getText().trim();
        if (transcript.isEmpty()) {
            deleteQuietly(target);
            throw BusinessException.badRequest("没有识别到清晰语音，请靠近麦克风重录，或改用文字报修");
        }
        if (transcript.length() > 2000) {
            transcript = transcript.substring(0, 2000);
        }
        VoiceRecord record = new VoiceRecord();
        record.setTicketId(null);
        record.setUploaderId(uploader.getId());
        record.setKind("DRAFT");
        record.setOriginalName(originalName);
        record.setStoredName(storedName);
        record.setMimeType(file.getContentType() == null ? "audio/" + ext : file.getContentType());
        record.setSizeBytes(file.getSize());
        record.setDurationMs(infer.getDurationMs());
        record.setTranscript(transcript);
        record.setStatus("SUCCESS");
        record.setCreatedAt(LocalDateTime.now());
        voiceMapper.insert(record);
        record.setUploaderName(uploader.getDisplayName());
        record.setElapsedMs(infer.getElapsedMs());
        record.setEngine(infer.getEngine());
        return record;
    }

    private AiInferResponse callInference(Path audioFile) {
        String base = properties.getAi().getBaseUrl().replaceAll("/+$", "");
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new FileSystemResource(audioFile.toFile()));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        try {
            URI uri = URI.create(base + "/infer");
            ResponseEntity<AiInferResponse> response = aiRestTemplate.postForEntity(
                    uri, new HttpEntity<>(body, headers), AiInferResponse.class);
            AiInferResponse result = response.getBody();
            if (result == null || !Boolean.TRUE.equals(result.getSuccess()) || result.getText() == null) {
                throw BusinessException.unavailable("语音识别服务没有返回有效结果，请稍后重试");
            }
            return result;
        } catch (ResourceAccessException e) {
            log.warn("AI service unavailable: {}", e.getMessage());
            throw BusinessException.unavailable("语音识别服务暂时不可用，请确认 AI 服务已启动，或改用文字报修");
        } catch (RestClientResponseException e) {
            log.warn("AI service error: status={}, body={}", e.getRawStatusCode(), e.getResponseBodyAsString());
            throw BusinessException.unavailable("语音识别暂时失败，请重试或改用文字报修");
        }
    }

    public VoiceRecord require(Long id) {
        VoiceRecord record = voiceMapper.findById(id);
        if (record == null) {
            throw BusinessException.notFound("语音记录不存在");
        }
        return record;
    }

    public ResponseEntity<Resource> content(Long id, User viewer) {
        VoiceRecord record = require(id);
        boolean allowed = viewer.getId().equals(record.getUploaderId()) || Roles.DISPATCHER.equals(viewer.getRole());
        if (!allowed && record.getTicketId() != null) {
            Ticket ticket = ticketMapper.findById(record.getTicketId());
            if (ticket != null) {
                allowed = (Roles.REPORTER.equals(viewer.getRole())
                        && (viewer.getId().equals(ticket.getReporterId())
                            || ticketMapper.countMergedChildrenForReporter(ticket.getId(), viewer.getId()) > 0
                            || resonanceMapper.countByTicketAndReporter(ticket.getId(), viewer.getId()) > 0))
                        || (Roles.TECHNICIAN.equals(viewer.getRole()) && viewer.getId().equals(ticket.getAssigneeId()));
            }
        }
        if (!allowed) {
            throw BusinessException.forbidden("无权访问这段语音");
        }
        Path base = voiceDir();
        Path file = base.resolve(record.getStoredName()).normalize();
        if (!file.startsWith(base) || !Files.isRegularFile(file)) {
            throw BusinessException.notFound("语音文件不存在或已被清理");
        }
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(record.getMimeType() == null ? "audio/wav" : record.getMimeType());
        } catch (Exception e) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"echo-voice-" + record.getId() + "\"")
                .body(new FileSystemResource(file.toFile()));
    }

    private Path voiceDir() {
        return Paths.get(properties.getUploadDir(), "voice").toAbsolutePath().normalize();
    }

    private static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return null;
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String extensionFromMime(String mime) {
        if (mime == null) {
            return null;
        }
        String type = mime.toLowerCase(Locale.ROOT).split(";")[0].trim();
        switch (type) {
            case "audio/wav":
            case "audio/x-wav":
            case "audio/wave":
                return "wav";
            case "audio/webm":
            case "video/webm":
                return "webm";
            case "audio/mpeg":
            case "audio/mp3":
                return "mp3";
            case "audio/mp4":
            case "audio/x-m4a":
            case "audio/m4a":
                return "m4a";
            case "audio/ogg":
                return "ogg";
            case "audio/flac":
            case "audio/x-flac":
                return "flac";
            case "audio/aac":
                return "aac";
            default:
                return null;
        }
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // best effort cleanup
        }
    }

    @lombok.Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AiInferResponse {
        private Boolean success;
        private String text;
        @JsonProperty("duration_ms")
        private Integer durationMs;
        @JsonProperty("elapsed_ms")
        private Long elapsedMs;
        private String engine;
    }
}
