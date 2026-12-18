package com.echo.workorder.service;

import com.echo.workorder.common.Urgency;
import com.echo.workorder.dto.AiDraftView;
import com.echo.workorder.dto.EchoCandidateView;
import com.echo.workorder.entity.FaultCategory;
import com.echo.workorder.entity.Location;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.VoiceRecord;
import com.echo.workorder.mapper.ReferenceMapper;
import com.echo.workorder.mapper.TicketMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 可解释的文本分诊：关键词匹配确定故障类别、标准地点、紧急程度与信息完整度。
 * 所有输出都是“建议值”，提交前由报修人在表单中确认或修改。
 */
@Service
@RequiredArgsConstructor
public class TriageService {
    private final ReferenceMapper referenceMapper;
    private final TicketMapper ticketMapper;

    private static final List<String> CRITICAL_WORDS = Arrays.asList(
            "漏电", "触电", "起火", "着火", "冒烟", "火花", "爆管", "燃气泄漏", "煤气泄漏", "浓烟", "电梯困人");
    private static final List<String> GLOBAL_RISK_WORDS = Arrays.asList(
            "滑倒", "摔倒", "受伤", "积水", "严重漏水", "漏水", "喷水", "跳闸", "停电", "电线裸露", "烧焦", "玻璃碎", "脱落");
    private static final List<String> EXPLICIT_URGENT_WORDS = Arrays.asList(
            "非常紧急", "十分紧急", "紧急", "很严重", "严重", "危险", "马上", "立刻", "尽快");
    private static final List<String> EXPLICIT_CALM_WORDS = Arrays.asList(
            "不急", "有空再修", "小问题", "不严重", "慢慢来");

    public AiDraftView analyzeVoice(VoiceRecord voice) {
        return analyze(voice.getTranscript(), voice);
    }

    public AiDraftView analyzeText(String text) {
        return analyze(text, null);
    }

    private AiDraftView analyze(String rawText, VoiceRecord voice) {
        String text = rawText == null ? "" : rawText.trim();
        String normalized = normalize(text);
        List<FaultCategory> categories = referenceMapper.listCategories();
        List<Location> locations = referenceMapper.listLocations();

        AiDraftView draft = new AiDraftView();
        draft.setTranscript(text);
        draft.setDescription(text);
        draft.setSignals(new ArrayList<>());
        if (voice != null) {
            draft.setVoiceId(voice.getId());
            draft.setDurationMs(voice.getDurationMs());
            draft.setElapsedMs(voice.getElapsedMs());
            draft.setAsrEngine(voice.getEngine() == null ? "SenseVoiceSmall" : voice.getEngine());
        } else {
            draft.setAsrEngine("文字智能整理");
        }

        // 1. 故障类型：命中关键词越长、越多，得分越高。
        FaultCategory best = null;
        List<String> bestHits = Collections.emptyList();
        int bestScore = 0;
        for (FaultCategory category : categories) {
            if ("OTHER".equals(category.getCode())) {
                continue;
            }
            List<String> hits = findHits(normalized, category.getKeywords());
            if (hits.isEmpty()) {
                continue;
            }
            int score = hits.stream().mapToInt(h -> normalize(h).length()).sum();
            if (score > bestScore) {
                bestScore = score;
                best = category;
                bestHits = hits;
            }
        }
        boolean fallback = best == null;
        if (fallback) {
            best = referenceMapper.findCategoryByCode("OTHER");
        }
        draft.setCategoryId(best.getId());
        draft.setCategoryName(best.getName());
        draft.setCareTips(best.getSafetyTip());
        if (fallback) {
            draft.getSignals().add("未匹配到明确的故障关键词，暂归入“其他报修”，请手动确认类型");
        } else {
            draft.getSignals().add("分类依据：命中“" + String.join("、", bestHits) + "”");
        }

        // 2. 地点：优先使用最长别名，避免“图书馆”和“图书馆三楼…”同时命中时选得过于笼统。
        Location location = null;
        String matchedAlias = null;
        int matchedLength = 0;
        for (Location candidate : locations) {
            List<String> aliases = new ArrayList<>();
            if (candidate.getFullName() != null) {
                aliases.add(candidate.getFullName());
            }
            if (candidate.getAliases() != null) {
                aliases.addAll(Arrays.asList(candidate.getAliases().split("[,，]")));
            }
            for (String alias : aliases) {
                String a = normalize(alias);
                if (!a.isEmpty() && normalized.contains(a) && a.length() > matchedLength) {
                    location = candidate;
                    matchedAlias = alias.trim();
                    matchedLength = a.length();
                }
            }
        }
        if (location != null) {
            draft.setLocationId(location.getId());
            draft.setLocationName(location.getFullName());
            draft.setLocationText(location.getFullName());
            draft.getSignals().add("地点依据：匹配到“" + matchedAlias + "”");
        } else {
            draft.getSignals().add("未识别到标准地点，请从地点列表选择或补充说明");
        }

        // 3. 紧急程度：安全风险优先于用户口语。
        String urgency = best.getDefaultUrgency() == null ? Urgency.NORMAL : best.getDefaultUrgency();
        LinkedHashSet<String> criticalHits = new LinkedHashSet<>(findHits(normalized, String.join(",", CRITICAL_WORDS)));
        List<String> categoryRisk = findHits(normalized, best.getRiskKeywords());
        List<String> globalRisk = findHits(normalized, String.join(",", GLOBAL_RISK_WORDS));
        LinkedHashSet<String> highHits = new LinkedHashSet<>(categoryRisk);
        highHits.addAll(globalRisk);
        highHits.removeAll(criticalHits);
        boolean safety = false;
        if (!criticalHits.isEmpty()) {
            urgency = Urgency.CRITICAL;
            safety = true;
            draft.getSignals().add("安全升级：命中“" + String.join("、", criticalHits) + "”，建议按紧急处理");
        } else if (!highHits.isEmpty()) {
            if (Urgency.rank(urgency) < Urgency.rank(Urgency.HIGH)) {
                urgency = Urgency.HIGH;
            }
            safety = true;
            draft.getSignals().add("安全提醒：命中“" + String.join("、", highHits) + "”，已提升紧急程度");
        } else {
            List<String> urgentWords = findHits(normalized, String.join(",", EXPLICIT_URGENT_WORDS));
            List<String> calmWords = findHits(normalized, String.join(",", EXPLICIT_CALM_WORDS));
            if (!urgentWords.isEmpty()) {
                if (Urgency.rank(urgency) < Urgency.rank(Urgency.HIGH)) {
                    urgency = Urgency.HIGH;
                }
                draft.getSignals().add("口语判断：出现“" + String.join("、", urgentWords) + "”，已提升紧急程度");
            } else if (!calmWords.isEmpty()) {
                urgency = Urgency.LOW;
                draft.getSignals().add("口语判断：出现“" + String.join("、", calmWords) + "”，已降低紧急程度");
            }
        }
        draft.setUrgency(urgency);
        draft.setSafetyFlag(safety);

        // 4. 信息完整度：这是规则透明度指标，不是模型识别准确率。
        int confidence = 30;
        if (!fallback) {
            confidence += 25;
        }
        if (location != null) {
            confidence += 25;
        }
        if (safety || !findHits(normalized, String.join(",", EXPLICIT_URGENT_WORDS)).isEmpty()) {
            confidence += 10;
        }
        if (bestHits.size() >= 2) {
            confidence += 5;
        }
        if (text.length() >= 12) {
            confidence += 5;
        }
        confidence = Math.min(95, confidence);
        draft.setConfidence(confidence);
        boolean needsManualReview = fallback || location == null || confidence < 70;
        draft.setNeedsManualReview(needsManualReview);
        if (needsManualReview) {
            draft.getSignals().add("信息待确认：请核对地点、故障类型和紧急程度后再提交");
        }

        // 5. 标题建议
        String title;
        if (fallback) {
            String brief = text.replaceAll("\\s+", " ");
            if (brief.length() > 26) {
                brief = brief.substring(0, 26) + "…";
            }
            title = "现场报修：" + brief;
        } else {
            title = (location != null ? location.getFullName() : "待确认地点") + " · " + best.getName();
        }
        if (title.length() > 120) {
            title = title.substring(0, 120);
        }
        draft.setTitle(title);

        // 6. 相似在办工单提示（只提示，不自动合并）
        if (location != null && !fallback) {
            List<Ticket> similar = ticketMapper.findSimilar(best.getId(), location.getId());
            if (!similar.isEmpty()) {
                draft.setDuplicateCount(similar.size());
                draft.setDuplicateHint("48 小时内已有 " + similar.size()
                        + " 条同地点、同类别的在办工单，提交前请确认是否重复报修。");
                List<EchoCandidateView> candidates = new ArrayList<>();
                for (Ticket item : similar) {
                    EchoCandidateView view = new EchoCandidateView();
                    view.setId(item.getId());
                    view.setTicketNo(item.getTicketNo());
                    view.setTitle(item.getTitle());
                    view.setDescription(item.getDescription());
                    view.setStatus(item.getStatus());
                    view.setUrgency(item.getUrgency());
                    view.setCreatedAt(item.getCreatedAt());
                    view.setLocationName(item.getLocationName());
                    view.setReporterId(item.getReporterId());
                    view.setReporterName(item.getReporterName());
                    view.setEchoCount(item.getEchoCount() == null ? 0 : item.getEchoCount());
                    view.setResonanceCount(item.getResonanceCount() == null ? 0 : item.getResonanceCount());
                    candidates.add(view);
                }
                draft.setSimilarTickets(candidates);
            }
        }
        return draft;
    }

    private static List<String> findHits(String normalizedText, String keywordList) {
        if (keywordList == null || keywordList.trim().isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> hits = new LinkedHashSet<>();
        for (String raw : keywordList.split("[,，]")) {
            String keyword = raw.trim();
            if (!keyword.isEmpty() && normalizedText.contains(normalize(keyword))) {
                hits.add(keyword);
            }
        }
        return new ArrayList<>(hits);
    }

    private static String normalize(String input) {
        if (input == null) {
            return "";
        }
        return input.toLowerCase(Locale.ROOT).replaceAll("[\\s，。,.、；;：:！!？?\\-—_（）()\\[\\]【】\"“”‘’]+", "");
    }
}
