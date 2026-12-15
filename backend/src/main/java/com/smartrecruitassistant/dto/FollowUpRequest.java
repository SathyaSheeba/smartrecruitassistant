package com.smartrecruitassistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record FollowUpRequest(
        @NotNull Long candidateId,
        Long applicationId,
        Long assignedTo,
        @NotBlank String title,
        String notes,
        @NotNull Instant dueAt
) {
}
