package com.smartrecruitassistant.dto;

import java.util.List;

public record CandidateJourneyResponse(
        CandidateResponse candidate,
        String currentRound,
        List<RoundItem> rounds,
        List<InterviewResponse> interviews
) {
    public record RoundItem(
            Long applicationId,
            String jobTitle,
            String fromStatus,
            String toStatus,
            String roundLabel,
            String notes,
            String changedAt
    ) {
    }
}
