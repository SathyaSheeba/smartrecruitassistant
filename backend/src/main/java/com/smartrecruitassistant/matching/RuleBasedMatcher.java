package com.smartrecruitassistant.matching;

import com.smartrecruitassistant.config.MatchingProperties;
import com.smartrecruitassistant.entity.Candidate;
import com.smartrecruitassistant.entity.JobOpening;
import com.smartrecruitassistant.entity.JobSkill;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Explainable Java scoring algorithm.
 * Skills 60%, experience 25%, location 15%. Weights are configurable.
 */
@Component
public class RuleBasedMatcher {

    private final SkillNormalizer skillNormalizer;
    private final MatchingProperties properties;

    public RuleBasedMatcher(SkillNormalizer skillNormalizer, MatchingProperties properties) {
        this.skillNormalizer = skillNormalizer;
        this.properties = properties;
    }

    public MatchBreakdown score(JobOpening job, Candidate candidate) {
        Set<String> candidateSkills = candidate.getSkills().stream()
                .map(skill -> skillNormalizer.normalize(skill.getName()))
                .collect(Collectors.toCollection(LinkedHashSet::new));

        List<String> required = job.getJobSkills().stream()
                .filter(JobSkill::isRequired)
                .map(jobSkill -> skillNormalizer.normalize(jobSkill.getSkill().getName()))
                .toList();
        List<String> preferred = job.getJobSkills().stream()
                .filter(jobSkill -> !jobSkill.isRequired())
                .map(jobSkill -> skillNormalizer.normalize(jobSkill.getSkill().getName()))
                .toList();

        List<String> matchedRequired = required.stream().filter(candidateSkills::contains).toList();
        List<String> missingRequired = required.stream().filter(skill -> !candidateSkills.contains(skill)).toList();
        List<String> matchedPreferred = preferred.stream().filter(candidateSkills::contains).toList();

        double requiredCoverage = required.isEmpty() ? 0.0 : (double) matchedRequired.size() / required.size();
        double preferredCoverage = preferred.isEmpty() ? requiredCoverage : (double) matchedPreferred.size() / preferred.size();
        double skillScore = preferred.isEmpty() ? requiredCoverage : (0.85 * requiredCoverage) + (0.15 * preferredCoverage);

        double experienceFit = experienceFit(job, candidate.getExperienceYears());
        double locationFit = locationFit(job.getLocation(), candidate.getLocation(), job.getEmploymentType());

        double ruleScore = round(
                (properties.getSkillWeight() * skillScore
                        + properties.getExperienceWeight() * experienceFit
                        + properties.getLocationWeight() * locationFit) * 100
        );

        List<String> matchedSkills = concat(matchedRequired, matchedPreferred);
        String explanation = "Matched " + matchedRequired.size() + " of " + required.size()
                + " required skills. Experience fit " + percent(experienceFit)
                + ". Location fit " + percent(locationFit)
                + ". Missing skills: " + (missingRequired.isEmpty() ? "none" : String.join(", ", missingRequired))
                + ". Recruiter review is required before any hiring decision.";

        return new MatchBreakdown(skillScore, experienceFit, locationFit, ruleScore, matchedSkills, missingRequired, explanation);
    }

    public double experienceFit(JobOpening job, BigDecimal candidateExperience) {
        double experience = candidateExperience == null ? 0.0 : candidateExperience.doubleValue();
        double min = job.getMinExperience() == null ? 0.0 : job.getMinExperience().doubleValue();
        Double max = job.getMaxExperience() == null ? null : job.getMaxExperience().doubleValue();
        if (experience >= min && (max == null || experience <= max)) {
            return 1.0;
        }
        if (experience < min) {
            double gap = min - experience;
            return Math.max(0.0, 1.0 - (gap / Math.max(min, 1.0)));
        }
        double over = experience - max;
        return Math.max(0.55, 1.0 - (over / 10.0));
    }

    public double locationFit(String jobLocation, String candidateLocation, String employmentType) {
        if (employmentType != null && employmentType.equalsIgnoreCase("REMOTE")) {
            return 1.0;
        }
        if (jobLocation == null || jobLocation.isBlank() || candidateLocation == null || candidateLocation.isBlank()) {
            return 0.5;
        }
        String job = jobLocation.trim().toLowerCase(Locale.ROOT);
        String candidate = candidateLocation.trim().toLowerCase(Locale.ROOT);
        if (job.equals(candidate) || candidate.contains(job) || job.contains(candidate)) {
            return 1.0;
        }
        String[] jobParts = job.split("[, ]+");
        String[] candidateParts = candidate.split("[, ]+");
        for (String left : jobParts) {
            for (String right : candidateParts) {
                if (!left.isBlank() && left.equals(right)) {
                    return 0.6;
                }
            }
        }
        return 0.2;
    }

    private List<String> concat(List<String> first, List<String> second) {
        return java.util.stream.Stream.concat(first.stream(), second.stream()).distinct().toList();
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private String percent(double value) {
        return Math.round(value * 100) + "%";
    }
}
