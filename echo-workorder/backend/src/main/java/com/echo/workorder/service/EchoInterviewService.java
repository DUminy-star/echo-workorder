package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.dto.AiDraftView;
import com.echo.workorder.dto.EchoInterviewRequest;
import com.echo.workorder.dto.EchoInterviewTurn;
import com.echo.workorder.dto.EchoInterviewView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * v1.4「回声会追问」：把一次性 AI 初稿升级为可解释的多轮线索澄清。
 * 接线员不是大模型自由聊天：它只依据分诊结果中缺失的线索，按固定优先级追问最多三轮，
 * 每次回答拼回原文重新跑同一套真实规则，再更新可人工修改的初稿。答案仍由本人核对后才提交。
 */
@Service
@RequiredArgsConstructor
public class EchoInterviewService {
    private final TriageService triageService;
    private static final int MAX_ROUNDS = 3;
    private static final List<String> ORDER = Arrays.asList("LOCATION", "DETAIL", "SAFETY", "URGENCY");

    public EchoInterviewView interview(EchoInterviewRequest request) {
        String original = request.getText() == null ? "" : request.getText().trim();
        List<EchoInterviewTurn> turns = request.getTurns() == null ? new ArrayList<>() : request.getTurns();
        if (turns.size() > MAX_ROUNDS) {
            throw BusinessException.badRequest("回声接线员最多追问三轮，更多情况可直接写在下方表单");
        }
        Set<String> answered = new HashSet<>();
        StringBuilder merged = new StringBuilder(original);
        for (EchoInterviewTurn turn : turns) {
            if (!ORDER.contains(turn.getQuestionId())) {
                throw BusinessException.badRequest("不支持的追问编号");
            }
            if (!answered.add(turn.getQuestionId())) {
                throw BusinessException.badRequest("同一个补充问题只需回答一次");
            }
            if (answered.size() > MAX_ROUNDS) {
                throw BusinessException.badRequest("回声接线员最多追问三轮");
            }
            merged.append("\n补充 ").append(answered.size()).append("：").append(turn.getAnswer().trim());
        }
        AiDraftView draft = triageService.analyzeText(merged.toString());
        EchoInterviewView view = new EchoInterviewView();
        view.setDraft(draft);
        view.setRound(turns.size());
        view.setMaxRounds(MAX_ROUNDS);
        String next = chooseNext(draft, answered);
        if (next == null) {
            view.setComplete(true);
            view.setClosing(turns.isEmpty()
                    ? "线索已经足够完整，回声接线员无需追问。请在下方核对并提交。"
                    : "补全完成！最新初稿已经根据你的回答重新整理，请核对下方字段。");
            return view;
        }
        if (turns.size() >= MAX_ROUNDS) {
            view.setComplete(true);
            view.setClosing("三轮追问已完成。已经尽力把线索补全，还缺的字段可在下方手动修改。");
            return view;
        }
        applyQuestion(view, next);
        return view;
    }

    private String chooseNext(AiDraftView draft, Set<String> answered) {
        for (String candidate : ORDER) {
            if (answered.contains(candidate)) {
                continue;
            }
            if ("LOCATION".equals(candidate) && draft.getLocationId() == null) return candidate;
            if ("DETAIL".equals(candidate) && "其他报修".equals(draft.getCategoryName())) return candidate;
            if ("SAFETY".equals(candidate) && !Boolean.TRUE.equals(draft.getSafetyFlag())) return candidate;
            if ("URGENCY".equals(candidate) && "NORMAL".equals(draft.getUrgency()) && !hasSpokenUrgency(draft)) return candidate;
        }
        return null;
    }

    private boolean hasSpokenUrgency(AiDraftView draft) {
        return draft.getSignals() != null && draft.getSignals().stream().anyMatch(s -> s.startsWith("口语判断"));
    }

    private void applyQuestion(EchoInterviewView view, String id) {
        view.setComplete(false);
        view.setQuestionId(id);
        if ("LOCATION".equals(id)) {
            view.setQuestion("这是在哪儿遇到的？告诉我楼宇和大致位置，比如“实验楼二楼走廊”。");
            view.setWhy("初稿还缺标准地点，接线员需要知道师傅该去哪里。");
            view.setPlaceholder("例如：实验楼二楼走廊，水已经流到楼梯口了");
            view.setQuickReplies(new ArrayList<>());
        } else if ("DETAIL".equals(id)) {
            view.setQuestion("具体是什么东西出了问题？说一个物件或现象就可以，比如“插座一直闪”或“水管在漏水”。");
            view.setWhy("暂时归入“其他报修”，再知道一个具体物件或现象，才更容易分派对的人。");
            view.setPlaceholder("例如：走廊的灯一直在闪，还有一点焦味");
            view.setQuickReplies(new ArrayList<>(Arrays.asList(
                    "是走廊的灯一直在闪，还有点焦味",
                    "是水管接头一直在漏水",
                    "是门锁卡住打不开了")));
        } else if ("SAFETY".equals(id)) {
            view.setQuestion("现场有没有漏电、冒烟焦味、地面积水或有人受伤？没有的话也可以直接告诉我。");
            view.setWhy("安全线索还不确定，先确认有没有触电、滑倒等风险，比派单速度更重要。");
            view.setPlaceholder("例如：有积水，地面很滑，已经放了提示牌");
            view.setQuickReplies(new ArrayList<>(Arrays.asList(
                    "没有漏电、积水或冒烟，只是使用不太方便",
                    "地面有积水，比较滑",
                    "有焦味或冒烟，需要马上处理")));
        } else {
            view.setQuestion("现在影响上课、通行或正常使用吗？比如“下午有考试，麻烦尽快”或“不急，可以晚点处理”。");
            view.setWhy("还判断不出要不要优先处理，请告诉我现场影响的程度。");
            view.setPlaceholder("例如：下午有考试，麻烦尽快来看看");
            view.setQuickReplies(new ArrayList<>(Arrays.asList(
                    "不影响上课，可以正常安排",
                    "下午有考试，麻烦尽快",
                    "现在已经不能使用了，很着急")));
        }
    }
}
