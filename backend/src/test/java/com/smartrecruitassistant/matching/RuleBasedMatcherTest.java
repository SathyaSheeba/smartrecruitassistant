package com.smartrecruitassistant.matching;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.smartrecruitassistant.config.MatchingProperties;
import com.smartrecruitassistant.entity.Candidate;
import com.smartrecruitassistant.entity.JobOpening;
import com.smartrecruitassistant.entity.JobSkill;
import com.smartrecruitassistant.entity.Skill;
import java.math.BigDecimal;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RuleBasedMatcherTest {

    private RuleBasedMatcher matcher;

    @BeforeEach
    void setUp() {
        matcher = new RuleBasedMatcher(new SkillNormalizer(), new MatchingProperties());
    }

    @Test
    void candidateWithAllRequiredSkillsScoresHigherThanCandidateWithNone() {
        JobOpening job = job("Bengaluru", "FULL_TIME", "3.0", "Java", "Spring Boot", "SQL");
        Candidate strong = candidate("Bengaluru", "4.0", "Java", "Spring Boot", "SQL");
        Candidate weak = candidate("Bengaluru", "4.0", "Python", "Django");

        MatchBreakdown strongScore = matcher.score(job, strong);
        MatchBreakdown weakScore = matcher.score(job, weak);

        assertTrue(strongScore.ruleScore() > weakScore.ruleScore());
        assertEquals(3, strongScore.matchedSkills().size());
        assertTrue(weakScore.missingSkills().containsAll(java.util.List.of("java", "spring boot", "sql")));
        assertTrue(weakScore.matchedSkills().isEmpty());
        assertTrue(weakScore.ruleScore() <= 40);
    }

    @Test
    void experienceInsideRangeGetsFullExperienceFit() {
        JobOpening job = job("Bengaluru", "FULL_TIME", "3.0", "Java");
        assertEquals(1.0, matcher.experienceFit(job, new BigDecimal("4.0")));
        assertTrue(matcher.experienceFit(job, new BigDecimal("1.0")) < 1.0);
    }

    @Test
    void remoteJobsTreatLocationAsCompatible() {
        assertEquals(1.0, matcher.locationFit("Bengaluru", "Chennai", "REMOTE"));
        assertEquals(1.0, matcher.locationFit("Bengaluru", "Bengaluru", "FULL_TIME"));
        assertTrue(matcher.locationFit("Bengaluru", "Chennai", "FULL_TIME") < 1.0);
    }

    private JobOpening job(String location, String type, String minExperience, String... required) {
        JobOpening job = new JobOpening();
        job.setLocation(location);
        job.setEmploymentType(type);
        job.setMinExperience(new BigDecimal(minExperience));
        job.setMaxExperience(new BigDecimal("8.0"));
        for (String name : required) {
            Skill skill = new Skill();
            skill.setName(name);
            skill.setNormalizedName(new SkillNormalizer().normalize(name));
            JobSkill jobSkill = new JobSkill();
            jobSkill.setSkill(skill);
            jobSkill.setRequired(true);
            job.addSkill(jobSkill);
        }
        return job;
    }

    private Candidate candidate(String location, String years, String... skills) {
        Candidate candidate = new Candidate();
        candidate.setLocation(location);
        candidate.setExperienceYears(new BigDecimal(years));
        Set<Skill> skillSet = new java.util.LinkedHashSet<>();
        for (String name : skills) {
            Skill skill = new Skill();
            skill.setName(name);
            skill.setNormalizedName(new SkillNormalizer().normalize(name));
            skillSet.add(skill);
        }
        candidate.setSkills(skillSet);
        return candidate;
    }
}
