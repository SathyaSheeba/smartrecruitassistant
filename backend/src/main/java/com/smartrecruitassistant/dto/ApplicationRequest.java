package com.smartrecruitassistant.dto;

import jakarta.validation.constraints.NotNull;

public record ApplicationRequest(
        @NotNull Long candidateId,
        @NotNull Long jobId,
        String source
) {
}
