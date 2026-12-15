package com.smartrecruitassistant.matching;

import java.util.List;

public record MatchBreakdown(
        double skillScore,
        double experienceFit,
        double locationFit,
        double ruleScore,
        List<String> matchedSkills,
        List<String> missingSkills,
        String explanation
) {
}
