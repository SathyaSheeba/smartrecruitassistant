package com.smartrecruitassistant.dto;

import java.time.Instant;

public record InterviewResponse(
        Long id,
        Long applicationId,
        String candidateName,
        String jobTitle,
        String interviewerName,
        Instant scheduledAt,
        int durationMinutes,
        String mode,
        String roundName,
        String status,
        String feedback,
        Integer rating
) {
}
