package com.smartrecruitassistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record InterviewRequest(
        @NotBlank String interviewerName,
        @NotNull Instant scheduledAt,
        Integer durationMinutes,
        String mode,
        String roundName
) {
}
