package com.smartrecruitassistant.dto;

import jakarta.validation.constraints.NotBlank;

public record StatusUpdateRequest(
        @NotBlank String status,
        String notes,
        String rejectionReason
) {
}
