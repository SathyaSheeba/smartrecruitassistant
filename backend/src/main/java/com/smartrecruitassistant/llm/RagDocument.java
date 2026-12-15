package com.smartrecruitassistant.llm;

public record RagDocument(
        String id,
        String sourceType,
        String title,
        String text,
        float[] vector
) {
}
