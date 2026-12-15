package com.smartrecruitassistant.dto;

import java.time.Instant;

public record FollowUpResponse(
        Long id,
        Long candidateId,
        String candidateName,
        Long applicationId,
        String assignedToName,
        String title,
        String notes,
        Instant dueAt,
        String status,
        boolean overdue,
        Instant completedAt
) {
}
