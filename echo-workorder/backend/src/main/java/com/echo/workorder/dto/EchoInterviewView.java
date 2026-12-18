package com.echo.workorder.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class EchoInterviewView {
    private AiDraftView draft;
    private boolean complete;
    private String questionId;
    private String question;
    private String why;
    private String placeholder;
    private List<String> quickReplies = new ArrayList<>();
    /** 已经回答的轮数。 */
    private int round;
    private int maxRounds = 3;
    private String closing;
}
