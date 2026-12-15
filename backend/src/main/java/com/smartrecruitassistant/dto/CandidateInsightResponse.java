package com.smartrecruitassistant.dto;

import java.util.List;

public record CandidateInsightResponse(
        CandidateJourneyResponse journey,
        String bestJobTitle,
        Double bestJobScore,
        List<SkillLevel> skillLevels,
        List<RoleMatch> roleMatches,
        List<RoundCount> roundCounts
) {
    public record SkillLevel(String skill, int level, String label, boolean requiredByBestJob) {
    }

    public record RoleMatch(Long jobId, String jobTitle, double score, List<String> matchedSkills, List<String> missingSkills) {
    }

    public record RoundCount(String round, long count) {
    }
}
