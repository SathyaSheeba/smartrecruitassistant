package com.smartrecruitassistant.dto;

import java.math.BigDecimal;
import java.util.List;

public record ResumePreviewResponse(
        String fileName,
        String extractedName,
        String extractedEmail,
        BigDecimal extractedExperience,
        List<String> extractedSkills,
        String extractedTextPreview,
        String note
) {
}
