package com.smartrecruitassistant.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record JobResponse(
        Long id,
        String title,
        String description,
        String location,
        String employmentType,
        BigDecimal minExperience,
        BigDecimal maxExperience,
        Integer salaryMin,
        Integer salaryMax,
        String status,
        Instant createdAt,
        List<String> requiredSkills,
        List<String> preferredSkills
) {
}
