package com.smartrecruitassistant.dto;

import java.util.List;

public record AssistantAskRequest(
        String question,
        Long jobId,
        List<ChatTurn> history,
        AssistantAction action
) {
    public record ChatTurn(String role, String content) {
    }
}
