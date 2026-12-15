package com.smartrecruitassistant.llm;

public record RetrievedChunk(
        String id,
        String sourceType,
        String title,
        String text,
        double score
) {
}
