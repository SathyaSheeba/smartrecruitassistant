package com.smartrecruitassistant.service;

import com.smartrecruitassistant.config.MatchingProperties;
import com.smartrecruitassistant.dto.CandidateResponse;
import com.smartrecruitassistant.dto.MatchResponse;
import com.smartrecruitassistant.entity.Application;
import com.smartrecruitassistant.entity.Candidate;
import com.smartrecruitassistant.entity.JobOpening;
import com.smartrecruitassistant.entity.MatchFeedback;
import com.smartrecruitassistant.entity.MatchResult;
import com.smartrecruitassistant.matching.MatchBreakdown;
import com.smartrecruitassistant.matching.RuleBasedMatcher;
import com.smartrecruitassistant.ml.MatchFeatures;
import com.smartrecruitassistant.ml.OnnxMatchPredictor;
import com.smartrecruitassistant.repository.ApplicationRepository;
import com.smartrecruitassistant.repository.CandidateRepository;
import com.smartrecruitassistant.repository.InterviewRepository;
import com.smartrecruitassistant.repository.MatchFeedbackRepository;
import com.smartrecruitassistant.repository.MatchResultRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MatchingService {

    private final JobService jobService;
    private final CandidateRepository candidateRepository;
    private final ApplicationRepository applicationRepository;
    private final InterviewRepository interviewRepository;
    private final MatchResultRepository matchResultRepository;
    private final MatchFeedbackRepository matchFeedbackRepository;
    private final RuleBasedMatcher ruleBasedMatcher;
    private final OnnxMatchPredictor onnxMatchPredictor;
    private final MatchingProperties matchingProperties;
    private final CandidateService candidateService;

    public MatchingService(
            JobService jobService,
            CandidateRepository candidateRepository,
            ApplicationRepository applicationRepository,
            InterviewRepository interviewRepository,
            MatchResultRepository matchResultRepository,
            MatchFeedbackRepository matchFeedbackRepository,
            RuleBasedMatcher ruleBasedMatcher,
            OnnxMatchPredictor onnxMatchPredictor,
            MatchingProperties matchingProperties,
            CandidateService candidateService
    ) {
        this.jobService = jobService;
        this.candidateRepository = candidateRepository;
        this.applicationRepository = applicationRepository;
        this.interviewRepository = interviewRepository;
        this.matchResultRepository = matchResultRepository;
        this.matchFeedbackRepository = matchFeedbackRepository;
        this.ruleBasedMatcher = ruleBasedMatcher;
        this.onnxMatchPredictor = onnxMatchPredictor;
        this.matchingProperties = matchingProperties;
        this.candidateService = candidateService;
    }

    @Transactional
    public synchronized List<MatchResponse> matchJob(Long jobId, boolean rediscoveryOnly) {
        JobOpening job = jobService.require(jobId);
        List<Candidate> candidates = candidateRepository.findByActiveTrueAndConsentToContactTrue();
        matchResultRepository.deleteByJobId(jobId);

        return candidates.stream()
                .map(candidate -> scoreCandidate(job, candidate, true))
                .filter(match -> !rediscoveryOnly || !match.previousApplications().isEmpty())
                .sorted(Comparator.comparingDouble(MatchResponse::finalScore).reversed())
                .toList();
    }

    @Transactional(readOnly = true)
    public MatchFeatures featuresFor(JobOpening job, Candidate candidate) {
        MatchBreakdown breakdown = ruleBasedMatcher.score(job, candidate);
        return buildFeatures(job, candidate, breakdown);
    }

    @Transactional(readOnly = true)
    public MatchResponse preview(JobOpening job, Candidate candidate) {
        return scoreCandidate(job, candidate, false);
    }

    @Transactional
    public void recordFeedback(Application application, boolean positive) {
        MatchFeatures features = featuresFor(application.getJob(), application.getCandidate());
        MatchFeedback feedback = new MatchFeedback();
        feedback.setApplication(application);
        feedback.setSkillOverlap(features.skillOverlap());
        feedback.setRequiredCoverage(features.requiredCoverage());
        feedback.setExperienceFit(features.experienceFit());
        feedback.setLocationMatch(features.locationMatch());
        feedback.setRecencyScore(features.recencyScore());
        feedback.setRejectionPressure(features.rejectionPressure());
        feedback.setInterviewHistory(features.interviewHistory());
        feedback.setPriorSelected(features.priorSelected());
        feedback.setShortlisted(positive ? 1 : 0);
        matchFeedbackRepository.save(feedback);
    }

    private MatchResponse scoreCandidate(JobOpening job, Candidate candidate) {
        return scoreCandidate(job, candidate, true);
    }

    private MatchResponse scoreCandidate(JobOpening job, Candidate candidate, boolean persist) {
        MatchBreakdown breakdown = ruleBasedMatcher.score(job, candidate);
        MatchFeatures features = buildFeatures(job, candidate, breakdown);
        double mlProbability = onnxMatchPredictor.predict(features);
        double blend = matchingProperties.getMlBlend();
        double finalScore = round(((1 - blend) * breakdown.ruleScore()) + (blend * mlProbability * 100));

        if (persist) {
            MatchResult stored = new MatchResult();
            stored.setJob(job);
            stored.setCandidate(candidate);
            stored.setRuleScore(BigDecimal.valueOf(breakdown.ruleScore()));
            stored.setMlProbability(BigDecimal.valueOf(mlProbability).setScale(4, RoundingMode.HALF_UP));
            stored.setFinalScore(BigDecimal.valueOf(finalScore));
            stored.setMatchedSkills(String.join(", ", breakdown.matchedSkills()));
            stored.setMissingSkills(String.join(", ", breakdown.missingSkills()));
            stored.setExplanation(breakdown.explanation() + " Model shortlist probability: " + Math.round(mlProbability * 100) + "%.");
            matchResultRepository.save(stored);
        }

        List<Application> history = applicationRepository.findByCandidateId(candidate.getId());
        boolean alreadyApplied = history.stream().anyMatch(application -> application.getJob().getId().equals(job.getId()));
        List<CandidateResponse.ApplicationHistoryItem> previous = history.stream()
                .map(application -> new CandidateResponse.ApplicationHistoryItem(
                        application.getId(),
                        application.getJob().getId(),
                        application.getJob().getTitle(),
                        application.getStatus(),
                        application.getAppliedAt()
                ))
                .toList();

        return new MatchResponse(
                candidate.getId(),
                candidate.getFullName(),
                candidate.getEmail(),
                candidate.getLocation(),
                candidate.getExperienceYears(),
                breakdown.ruleScore(),
                round4(mlProbability),
                finalScore,
                breakdown.matchedSkills(),
                breakdown.missingSkills(),
                breakdown.experienceFit(),
                breakdown.locationFit(),
                breakdown.explanation() + " Model shortlist probability: " + Math.round(mlProbability * 100) + "%.",
                alreadyApplied,
                previous
        );
    }

    private MatchFeatures buildFeatures(JobOpening job, Candidate candidate, MatchBreakdown breakdown) {
        long requiredCount = job.getJobSkills().stream().filter(skill -> skill.isRequired()).count();
        double requiredCoverage = requiredCount == 0 ? 0 : (requiredCount - breakdown.missingSkills().size()) / (double) requiredCount;
        double skillOverlap = candidate.getSkills().isEmpty()
                ? 0
                : breakdown.matchedSkills().size() / (double) Math.max(candidate.getSkills().size(), 1);
        Instant last = candidate.getLastActivityAt() == null ? candidate.getCreatedAt() : candidate.getLastActivityAt();
        long days = last == null ? 30 : Math.max(0, Duration.between(last, Instant.now()).toDays());
        double recency = Math.max(0, 1.0 - Math.min(days, 180) / 180.0);

        List<Application> history = applicationRepository.findByCandidateId(candidate.getId());
        long rejections = history.stream().filter(application -> "REJECTED".equals(application.getStatus())).count();
        long selected = history.stream().filter(application -> "SELECTED".equals(application.getStatus())).count();
        long interviews = interviewRepository.countByApplicationCandidateId(candidate.getId());

        return new MatchFeatures(
                clamp(skillOverlap),
                clamp(requiredCoverage),
                clamp(breakdown.experienceFit()),
                clamp(breakdown.locationFit()),
                clamp(recency),
                clamp(Math.min(1.0, rejections / 3.0)),
                clamp(Math.min(1.0, interviews / 3.0)),
                selected > 0 ? 1.0 : 0.0
        );
    }

    private double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private double round4(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
