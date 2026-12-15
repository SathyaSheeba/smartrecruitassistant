package com.smartrecruitassistant.dto;

import java.math.BigDecimal;
import java.util.List;

public record MatchResponse(
        Long candidateId,
        String candidateName,
        String email,
        String location,
        BigDecimal experienceYears,
        double ruleScore,
        Double mlProbability,
        double finalScore,
        List<String> matchedSkills,
        List<String> missingSkills,
        double experienceFit,
        double locationFit,
        String explanation,
        boolean alreadyApplied,
        List<CandidateResponse.ApplicationHistoryItem> previousApplications
) {
}
