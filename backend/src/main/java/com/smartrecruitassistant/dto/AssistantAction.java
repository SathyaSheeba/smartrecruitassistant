package com.smartrecruitassistant.dto;

import java.util.Map;

public record AssistantAction(
        String type,
        Map<String, Object> payload
) {
}
