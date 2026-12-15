package com.smartrecruitassistant.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CandidateResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        String location,
        BigDecimal experienceYears,
        String education,
        String availability,
        boolean consentToContact,
        String contactPreference,
        String resumeFileName,
        String summary,
        boolean active,
        Instant lastActivityAt,
        List<String> skills,
        List<ApplicationHistoryItem> applicationHistory
) {
    public record ApplicationHistoryItem(
            Long applicationId,
            Long jobId,
            String jobTitle,
            String status,
            Instant appliedAt
    ) {
    }
}
