package com.smartrecruitassistant.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

public record JobRequest(
        @NotBlank String title,
        @NotBlank String description,
        String location,
        @NotBlank String employmentType,
        @NotNull @DecimalMin("0.0") BigDecimal minExperience,
        BigDecimal maxExperience,
        Integer salaryMin,
        Integer salaryMax,
        @NotEmpty(message = "A job must have at least one required skill") List<String> requiredSkills,
        List<String> preferredSkills
) {
}
