package com.smartrecruitassistant.dto;

import java.time.Instant;

public record ApplicationResponse(
        Long id,
        Long candidateId,
        String candidateName,
        String candidateEmail,
        Long jobId,
        String jobTitle,
        String status,
        String source,
        String decisionNotes,
        String rejectionReason,
        Instant appliedAt,
        Instant updatedAt
) {
}
