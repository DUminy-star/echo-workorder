package com.echo.workorder.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * v1.5「回声参谋」：给调度员／到场技师的行动卡。
 * 每一项都标明来源：实时工单字段、真实并单／共鸣原文、时间线叮嘱或已闭环案例原文，
 * 工具提示是系统按故障品类的显式预设，不冒充历史事实，也不把行动卡当成维修规范。
 */
@Data
public class EchoActionBriefView {
    private Long ticketId;
    private String ticketNo;
    private String title;
    private String categoryCode;
    private String categoryName;
    private String locationName;
    private String status;
    private String urgency;
    private Boolean safetyFlag;
    private String assigneeName;
    private String assigneeTitle;
    private String assigneeSkillTags;
    private LocalDateTime generatedAt;

    /** 按品类给出的行动原则；headlineSource 明示这是系统内置提示，不是模型生成事实。 */
    private String headline;
    private String headlineSource;
    /** 由当前真实字段拼成的 30 秒行动速读，不预测到达时间、不替代现场判断。 */
    private String readout;

    private List<BriefItem> beforeYouGo = new ArrayList<>();
    private List<FieldVoice> fieldVoices = new ArrayList<>();
    private List<HistoryPrescription> historyPrescriptions = new ArrayList<>();
    private List<ResponseCue> responseCues = new ArrayList<>();

    /** 给页面显示的真实证据数量，不是可信度评分。 */
    private int evidenceCount;
    private int historyCaseCount;
    private int historicalAverageMinutes;
    private String boundary;

    @Data
    public static class BriefItem {
        private String kind;       // SAFETY / TOOLS / HANDOFF / REMARK
        private String title;
        private String detail;
        private String evidence;
        private boolean urgent;
    }

    @Data
    public static class FieldVoice {
        private String sourceType; // ORIGINAL / MERGED / RESONATED
        private String sourceLabel;
        private String author;
        private String text;
        private String reference;
        private boolean withVoice;
        private Integer voiceSeconds;
    }

    @Data
    public static class HistoryPrescription {
        private String ticketNo;
        private String title;
        private String locationName;
        private String resolutionNote;
        private List<String> moves = new ArrayList<>();
        private int resolveMinutes;
        private Integer satisfaction;
        private boolean sameLocation;
        private String evidence;
    }

    @Data
    public static class ResponseCue {
        private String kind;       // MERGED / RESONATED
        private String audience;
        private String quote;
        private String ask;
        private String evidence;
    }
}
