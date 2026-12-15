package com.smartrecruitassistant.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

public record CandidateRequest(
        @NotBlank String fullName,
        @NotBlank @Email String email,
        String phone,
        String location,
        @NotNull @DecimalMin(value = "0.0", message = "Experience cannot be negative") BigDecimal experienceYears,
        String education,
        String availability,
        Boolean consentToContact,
        String contactPreference,
        String summary,
        @NotEmpty List<String> skills
) {
}
