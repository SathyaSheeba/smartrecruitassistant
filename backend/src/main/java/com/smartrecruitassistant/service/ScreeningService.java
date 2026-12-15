package com.smartrecruitassistant.service;

import com.smartrecruitassistant.dto.ApplicationRequest;
import com.smartrecruitassistant.dto.CandidateInsightResponse;
import com.smartrecruitassistant.dto.CandidateJourneyResponse;
import com.smartrecruitassistant.dto.InterviewResponse;
import com.smartrecruitassistant.dto.JobRequest;
import com.smartrecruitassistant.dto.JobResponse;
import com.smartrecruitassistant.entity.Application;
import com.smartrecruitassistant.entity.ApplicationStatusHistory;
import com.smartrecruitassistant.entity.Candidate;
import com.smartrecruitassistant.entity.Interview;
import com.smartrecruitassistant.entity.JobOpening;
import com.smartrecruitassistant.entity.JobSkill;
import com.smartrecruitassistant.entity.Skill;
import com.smartrecruitassistant.exception.ApiException;
import com.smartrecruitassistant.matching.MatchBreakdown;
import com.smartrecruitassistant.matching.RuleBasedMatcher;
import com.smartrecruitassistant.matching.SkillNormalizer;
import com.smartrecruitassistant.ml.MatchFeatures;
import com.smartrecruitassistant.ml.OnnxMatchPredictor;
import com.smartrecruitassistant.repository.ApplicationRepository;
import com.smartrecruitassistant.repository.ApplicationStatusHistoryRepository;
import com.smartrecruitassistant.repository.CandidateRepository;
import com.smartrecruitassistant.repository.InterviewRepository;
import com.smartrecruitassistant.repository.JobOpeningRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ScreeningService {

    private static final Pattern EXPERIENCE = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*\\+?\\s*(?:years|yrs)", Pattern.CASE_INSENSITIVE);
    private static final List<String> SKILL_DICTIONARY = List.of(
            "java", "spring boot", "sql", "mysql", "react", "javascript", "python", "html", "css",
            "docker", "aws", "hibernate", "rest", "git", "node.js", "typescript", "figma", "ui design"
    );

    private final ResumeService resumeService;
    private final JobService jobService;
    private final CandidateRepository candidateRepository;
    private final CandidateService candidateService;
    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository historyRepository;
    private final InterviewRepository interviewRepository;
    private final ApplicationService applicationService;
    private final InterviewService interviewService;
    private final RuleBasedMatcher ruleBasedMatcher;
    private final MatchingService matchingService;
    private final OnnxMatchPredictor onnxMatchPredictor;
    private final SkillNormalizer skillNormalizer;
    private final JobOpeningRepository jobOpeningRepository;
    private final EmailAssistantService emailAssistantService;

    public ScreeningService(
            ResumeService resumeService,
            JobService jobService,
            CandidateRepository candidateRepository,
            CandidateService candidateService,
            ApplicationRepository applicationRepository,
            ApplicationStatusHistoryRepository historyRepository,
            InterviewRepository interviewRepository,
            ApplicationService applicationService,
            InterviewService interviewService,
            RuleBasedMatcher ruleBasedMatcher,
            MatchingService matchingService,
            OnnxMatchPredictor onnxMatchPredictor,
            SkillNormalizer skillNormalizer,
            JobOpeningRepository jobOpeningRepository,
            EmailAssistantService emailAssistantService
    ) {
        this.resumeService = resumeService;
        this.jobService = jobService;
        this.candidateRepository = candidateRepository;
        this.candidateService = candidateService;
        this.applicationRepository = applicationRepository;
        this.historyRepository = historyRepository;
        this.interviewRepository = interviewRepository;
        this.applicationService = applicationService;
        this.interviewService = interviewService;
        this.ruleBasedMatcher = ruleBasedMatcher;
        this.matchingService = matchingService;
        this.onnxMatchPredictor = onnxMatchPredictor;
        this.skillNormalizer = skillNormalizer;
        this.jobOpeningRepository = jobOpeningRepository;
        this.emailAssistantService = emailAssistantService;
    }

    @Transactional
    public Map<String, Object> validateRole(String role, String location, String jdText, MultipartFile jdFile) {
        if (role == null || role.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Role is required");
        }
        String description = jdText == null ? "" : jdText.trim();
        if ((description.isBlank()) && jdFile != null && !jdFile.isEmpty()) {
            description = resumeService.extractDocument(jdFile);
        }
        if (description.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Upload a job description or paste the JD text");
        }

        List<String> requiredSkills = extractSkills(description);
        if (requiredSkills.isEmpty()) {
            requiredSkills = List.of("Communication");
        }
        BigDecimal minExperience = extractExperience(description);
        JobResponse job = jobService.create(new JobRequest(
                role.trim(),
                description,
                location == null || location.isBlank() ? "Bengaluru" : location.trim(),
                description.toLowerCase(Locale.ROOT).contains("remote") ? "REMOTE" : "FULL_TIME",
                minExperience,
                null,
                null,
                null,
                requiredSkills,
                List.of()
        ));
        JobOpening opening = jobService.require(job.id());

        List<Map<String, Object>> candidates = candidateRepository.findAll().stream()
                .filter(Candidate::isActive)
                .map(candidate -> validateCandidate(opening, candidate))
                .sorted(Comparator.comparingDouble((Map<String, Object> item) -> ((Number) item.get("finalScore")).doubleValue()).reversed())
                .toList();

        long validated = candidates.stream().filter(item -> "VALIDATED".equals(item.get("validationStatus"))).count();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("job", job);
        body.put("role", job.title());
        body.put("requiredSkills", requiredSkills);
        body.put("minExperience", minExperience);
        body.put("jdPreview", description.length() > 500 ? description.substring(0, 500) : description);
        body.put("candidateCount", candidates.size());
        body.put("validatedCount", validated);
        body.put("candidates", candidates);
        body.put("note", "Validation ranks every active candidate. Recruiters decide who enters the initial screen.");
        return body;
    }

    @Transactional
    public Map<String, Object> startInitialScreen(Long jobId) {
        JobOpening job = jobService.require(jobId);
        List<Map<String, Object>> started = new ArrayList<>();
        for (Candidate candidate : candidateRepository.findAll()) {
            if (!candidate.isActive()) {
                continue;
            }
            Map<String, Object> validation = validateCandidate(job, candidate);
            if (!"VALIDATED".equals(validation.get("validationStatus"))) {
                continue;
            }
            Application application = applicationRepository.findByCandidateIdAndJobId(candidate.getId(), jobId).orElse(null);
            if (application == null) {
                applicationService.create(new ApplicationRequest(candidate.getId(), jobId, "AI_SCREEN"));
                application = applicationRepository.findByCandidateIdAndJobId(candidate.getId(), jobId).orElseThrow();
            }
            Map<String, Object> row = new LinkedHashMap<>(validation);
            row.put("applicationId", application.getId());
            row.put("currentRound", roundLabel(application.getStatus()));
            row.put("applicationStatus", application.getStatus());
            started.add(row);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("jobId", jobId);
        body.put("jobTitle", job.getTitle());
        body.put("round", "Initial screen");
        body.put("startedCount", started.size());
        body.put("candidates", started);
        Map<String, Object> email = emailAssistantService.sendScreeningInvites(jobId);
        body.put("email", email);
        body.put("emailsSent", email.get("sentCount"));
        body.put("note", "Initial screen is open for validated candidates. The email assistant checked consent and sent screening invites. Hiring decisions stay with the recruiter.");
        return body;
    }

    @Transactional(readOnly = true)
    public CandidateJourneyResponse journey(Long candidateId) {
        Candidate candidate = candidateService.requireActiveOrAny(candidateId);
        List<Application> applications = applicationRepository.findByCandidateId(candidateId);
        String currentRound = applications.stream()
                .max(Comparator.comparing(Application::getUpdatedAt))
                .map(application -> roundLabel(application.getStatus()))
                .orElse("Not in a hiring round");

        List<CandidateJourneyResponse.RoundItem> rounds = new ArrayList<>();
        List<InterviewResponse> interviews = new ArrayList<>();
        for (Application application : applications) {
            List<ApplicationStatusHistory> history = historyRepository.findByApplicationIdOrderByChangedAtDesc(application.getId());
            if (history.isEmpty()) {
                rounds.add(new CandidateJourneyResponse.RoundItem(
                        application.getId(),
                        application.getJob().getTitle(),
                        null,
                        application.getStatus(),
                        roundLabel(application.getStatus()),
                        "Current hiring round",
                        application.getUpdatedAt() == null ? null : application.getUpdatedAt().toString()
                ));
            } else {
                for (int i = history.size() - 1; i >= 0; i--) {
                    ApplicationStatusHistory item = history.get(i);
                    rounds.add(new CandidateJourneyResponse.RoundItem(
                            application.getId(),
                            application.getJob().getTitle(),
                            item.getFromStatus(),
                            item.getToStatus(),
                            roundLabel(item.getToStatus()),
                            item.getNotes(),
                            item.getChangedAt() == null ? null : item.getChangedAt().toString()
                    ));
                }
            }
            for (Interview interview : interviewRepository.findByApplicationId(application.getId())) {
                interviews.add(interviewService.toResponse(interview));
            }
        }
        interviews.sort(Comparator.comparing(InterviewResponse::scheduledAt));
        return new CandidateJourneyResponse(candidateService.toResponse(candidate, true), currentRound, rounds, interviews);
    }

    public Map<String, Object> draftJob(String title, String location, String description) {
        String text = description == null ? "" : description.trim();
        if (text.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A job description is required before I can post the role");
        }
        List<String> requiredSkills = extractSkills(text);
        if (requiredSkills.isEmpty()) {
            requiredSkills = List.of("Communication");
        }
        String labeledTitle = labeledTitle(text);
        String resolvedTitle = title == null || title.isBlank()
                ? (labeledTitle.isBlank() ? inferTitle(text, requiredSkills) : labeledTitle)
                : title.trim();
        String resolvedLocation = location == null || location.isBlank()
                ? (text.toLowerCase(Locale.ROOT).contains("remote") ? "Remote" : "Bengaluru")
                : location.trim();
        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("title", resolvedTitle);
        draft.put("location", resolvedLocation);
        draft.put("description", text);
        draft.put("employmentType", text.toLowerCase(Locale.ROOT).contains("remote") ? "REMOTE" : "FULL_TIME");
        draft.put("minExperience", extractExperience(text));
        draft.put("requiredSkills", requiredSkills);
        draft.put("preferredSkills", List.of());
        return draft;
    }

    @Transactional
    public JobResponse postDraft(Map<String, Object> draft) {
        @SuppressWarnings("unchecked")
        List<String> required = (List<String>) draft.getOrDefault("requiredSkills", List.of("Communication"));
        @SuppressWarnings("unchecked")
        List<String> preferred = (List<String>) draft.getOrDefault("preferredSkills", List.of());
        Object experience = draft.get("minExperience");
        BigDecimal minExperience = experience instanceof BigDecimal value
                ? value
                : new BigDecimal(String.valueOf(experience == null ? "2" : experience));
        return jobService.create(new JobRequest(
                String.valueOf(draft.get("title")),
                String.valueOf(draft.get("description")),
                String.valueOf(draft.getOrDefault("location", "Bengaluru")),
                String.valueOf(draft.getOrDefault("employmentType", "FULL_TIME")),
                minExperience,
                null,
                null,
                null,
                required,
                preferred
        ));
    }

    public Map<String, Object> analyzeUpload(String filename, String text) {
        String body = text == null ? "" : text.trim();
        if (body.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The uploaded file did not contain readable text");
        }
        boolean jobDescription = looksLikeJobDescription(filename, body);
        Map<String, Object> bodyMap = new LinkedHashMap<>();
        bodyMap.put("fileName", filename);
        bodyMap.put("documentType", jobDescription ? "JOB_DESCRIPTION" : "RESUME");
        bodyMap.put("preview", body.length() > 420 ? body.substring(0, 420) : body);
        if (jobDescription) {
            Map<String, Object> draft = draftJob(null, null, body);
            bodyMap.put("draft", draft);
            bodyMap.put("roleMatches", List.of());
            return bodyMap;
        }
        Candidate probe = probeCandidate(body);
        List<Map<String, Object>> matches = jobOpeningRepository.findAll().stream()
                .filter(job -> "OPEN".equals(job.getStatus()))
                .map(job -> scoreProbe(job, probe))
                .sorted(Comparator.comparingDouble((Map<String, Object> item) -> ((Number) item.get("score")).doubleValue()).reversed())
                .toList();
        bodyMap.put("candidateName", probe.getFullName());
        bodyMap.put("email", probe.getEmail());
        bodyMap.put("location", probe.getLocation());
        bodyMap.put("experienceYears", probe.getExperienceYears());
        bodyMap.put("skills", probe.getSkills().stream().map(Skill::getName).sorted().toList());
        bodyMap.put("roleMatches", matches);
        bodyMap.put("bestRole", matches.isEmpty() ? null : matches.get(0));
        return bodyMap;
    }

    @Transactional(readOnly = true)
    public CandidateInsightResponse insight(Long candidateId) {
        CandidateJourneyResponse journey = journey(candidateId);
        Candidate candidate = candidateService.requireActiveOrAny(candidateId);
        List<CandidateInsightResponse.RoleMatch> roleMatches = jobOpeningRepository.findAll().stream()
                .filter(job -> "OPEN".equals(job.getStatus()))
                .map(job -> {
                    MatchBreakdown breakdown = ruleBasedMatcher.score(job, candidate);
                    return new CandidateInsightResponse.RoleMatch(
                            job.getId(),
                            job.getTitle(),
                            breakdown.ruleScore(),
                            breakdown.matchedSkills(),
                            breakdown.missingSkills()
                    );
                })
                .sorted(Comparator.comparingDouble(CandidateInsightResponse.RoleMatch::score).reversed())
                .toList();
        CandidateInsightResponse.RoleMatch best = roleMatches.isEmpty() ? null : roleMatches.get(0);
        Set<String> required = new HashSet<>();
        if (best != null) {
            jobService.require(best.jobId()).getJobSkills().stream()
                    .filter(skill -> skill.isRequired())
                    .forEach(skill -> required.add(skillNormalizer.normalize(skill.getSkill().getName())));
        }
        double years = candidate.getExperienceYears() == null ? 0 : candidate.getExperienceYears().doubleValue();
        List<CandidateInsightResponse.SkillLevel> skillLevels = candidate.getSkills().stream()
                .map(skill -> {
                    int level = skillLevel(years, required.contains(skillNormalizer.normalize(skill.getName())));
                    return new CandidateInsightResponse.SkillLevel(
                            skill.getName(),
                            level,
                            levelLabel(level),
                            required.contains(skillNormalizer.normalize(skill.getName()))
                    );
                })
                .sorted(Comparator.comparing(CandidateInsightResponse.SkillLevel::skill))
                .toList();
        Map<String, Long> counts = new LinkedHashMap<>();
        for (CandidateJourneyResponse.RoundItem round : journey.rounds()) {
            counts.merge(round.roundLabel(), 1L, Long::sum);
        }
        List<CandidateInsightResponse.RoundCount> roundCounts = counts.entrySet().stream()
                .map(entry -> new CandidateInsightResponse.RoundCount(entry.getKey(), entry.getValue()))
                .toList();
        return new CandidateInsightResponse(
                journey,
                best == null ? null : best.jobTitle(),
                best == null ? null : best.score(),
                skillLevels,
                roleMatches,
                roundCounts
        );
    }

    public String extractUpload(MultipartFile file) {
        return resumeService.extractDocument(file);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> rankAgainstDraft(Map<String, Object> draft) {
        JobOpening job = new JobOpening();
        job.setTitle(String.valueOf(draft.get("title")));
        job.setDescription(String.valueOf(draft.get("description")));
        job.setLocation(String.valueOf(draft.getOrDefault("location", "Bengaluru")));
        job.setEmploymentType(String.valueOf(draft.getOrDefault("employmentType", "FULL_TIME")));
        Object experience = draft.get("minExperience");
        job.setMinExperience(experience instanceof BigDecimal value ? value : new BigDecimal(String.valueOf(experience == null ? "2" : experience)));
        job.setStatus("OPEN");
        @SuppressWarnings("unchecked")
        List<String> required = (List<String>) draft.getOrDefault("requiredSkills", List.of());
        for (String skillName : required) {
            Skill skill = new Skill();
            skill.setName(skillName);
            skill.setNormalizedName(skillNormalizer.normalize(skillName));
            JobSkill jobSkill = new JobSkill();
            jobSkill.setSkill(skill);
            jobSkill.setRequired(true);
            job.addSkill(jobSkill);
        }
        return candidateRepository.findAll().stream()
                .filter(Candidate::isActive)
                .map(candidate -> validateCandidate(job, candidate))
                .sorted(Comparator.comparingDouble((Map<String, Object> item) -> ((Number) item.get("finalScore")).doubleValue()).reversed())
                .toList();
    }

    private Map<String, Object> scoreProbe(JobOpening job, Candidate probe) {
        MatchBreakdown breakdown = ruleBasedMatcher.score(job, probe);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("jobId", job.getId());
        item.put("jobTitle", job.getTitle());
        item.put("score", breakdown.ruleScore());
        item.put("matchedSkills", breakdown.matchedSkills());
        item.put("missingSkills", breakdown.missingSkills());
        item.put("explanation", breakdown.explanation());
        return item;
    }

    private Candidate probeCandidate(String text) {
        Candidate candidate = new Candidate();
        String firstLine = text.lines().map(String::trim).filter(line -> !line.isBlank()).findFirst().orElse("Uploaded candidate");
        candidate.setFullName(firstLine.length() > 80 ? "Uploaded candidate" : firstLine);
        Matcher email = Pattern.compile("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", Pattern.CASE_INSENSITIVE).matcher(text);
        candidate.setEmail(email.find() ? email.group() : "");
        candidate.setLocation(text.toLowerCase(Locale.ROOT).contains("remote") ? "Remote" : "Bengaluru");
        candidate.setExperienceYears(extractExperience(text));
        candidate.setConsentToContact(true);
        Set<Skill> skills = new HashSet<>();
        for (String skillName : extractSkills(text)) {
            Skill skill = new Skill();
            skill.setName(skillName);
            skill.setNormalizedName(skillNormalizer.normalize(skillName));
            skills.add(skill);
        }
        candidate.setSkills(skills);
        return candidate;
    }

    private boolean looksLikeJobDescription(String filename, String text) {
        String lowerName = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        String lower = text.toLowerCase(Locale.ROOT);
        if (lowerName.contains("jd") || lowerName.contains("job") || lowerName.contains("description")) {
            return true;
        }
        int jdSignals = 0;
        if (lower.contains("job description") || lower.contains("responsibilities") || lower.contains("we are looking")) jdSignals++;
        if (lower.contains("required skills") || lower.contains("must have")) jdSignals++;
        if (lower.contains("years") && (lower.contains("role") || lower.contains("position"))) jdSignals++;
        int resumeSignals = 0;
        if (lower.contains("experience") && lower.contains("education")) resumeSignals++;
        if (Pattern.compile("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", Pattern.CASE_INSENSITIVE).matcher(text).find()) resumeSignals++;
        if (lower.contains("resume") || lower.contains("curriculum vitae") || lower.contains("objective")) resumeSignals++;
        return jdSignals >= resumeSignals && jdSignals > 0;
    }

    private String labeledTitle(String text) {
        Matcher matcher = Pattern.compile("(?im)^(?:role|title|position)\\s*[:\\-]\\s*(.+)$").matcher(text);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return "";
    }

    private String inferTitle(String text, List<String> skills) {
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("frontend") || skills.stream().anyMatch(skill -> skill.equalsIgnoreCase("React"))) {
            return "Frontend Developer";
        }
        if (lower.contains("designer") || skills.stream().anyMatch(skill -> skill.equalsIgnoreCase("Figma"))) {
            return "UI Designer";
        }
        if (lower.contains("platform")) {
            return "Platform Engineer";
        }
        if (skills.stream().anyMatch(skill -> skill.equalsIgnoreCase("Java"))) {
            return "Java Backend Engineer";
        }
        return "Open Role";
    }

    private int skillLevel(double years, boolean requiredMatch) {
        int level = years >= 7 ? 5 : years >= 5 ? 4 : years >= 3 ? 3 : years >= 1 ? 2 : 1;
        if (requiredMatch) {
            level = Math.min(5, level + 1);
        }
        return level;
    }

    private String levelLabel(int level) {
        return switch (level) {
            case 5 -> "Expert";
            case 4 -> "Advanced";
            case 3 -> "Intermediate";
            case 2 -> "Working";
            default -> "Foundational";
        };
    }

    private Map<String, Object> validateCandidate(JobOpening job, Candidate candidate) {
        MatchBreakdown breakdown = ruleBasedMatcher.score(job, candidate);
        MatchFeatures features = matchingService.featuresFor(job, candidate);
        double mlProbability = onnxMatchPredictor.predict(features);
        double finalScore = Math.round(((0.70 * breakdown.ruleScore()) + (0.30 * mlProbability * 100)) * 100.0) / 100.0;

        String status;
        String reason;
        if (!candidate.isConsentToContact()) {
            status = "BLOCKED";
            reason = "Candidate has not given consent to contact.";
        } else if (breakdown.missingSkills().size() == job.getJobSkills().stream().filter(skill -> skill.isRequired()).count()
                && !job.getJobSkills().isEmpty()) {
            status = "NEEDS_REVIEW";
            reason = "No required JD skills matched. Recruiter review is needed before screening.";
        } else if (breakdown.experienceFit() < 0.5) {
            status = "NEEDS_REVIEW";
            reason = "Experience is below the JD expectation.";
        } else if (breakdown.ruleScore() >= 55) {
            status = "VALIDATED";
            reason = "Profile matches the uploaded role and JD closely enough for initial screen.";
        } else {
            status = "NEEDS_REVIEW";
            reason = "Partial JD match. Recruiter can still review this profile.";
        }

        Application existing = applicationRepository.findByCandidateIdAndJobId(candidate.getId(), job.getId()).orElse(null);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("candidateId", candidate.getId());
        item.put("candidateName", candidate.getFullName());
        item.put("email", candidate.getEmail());
        item.put("location", candidate.getLocation());
        item.put("experienceYears", candidate.getExperienceYears());
        item.put("skills", candidate.getSkills().stream().map(skill -> skill.getName()).sorted().toList());
        item.put("validationStatus", status);
        item.put("validationReason", reason);
        item.put("ruleScore", breakdown.ruleScore());
        item.put("mlProbability", Math.round(mlProbability * 10000.0) / 10000.0);
        item.put("finalScore", finalScore);
        item.put("matchedSkills", breakdown.matchedSkills());
        item.put("missingSkills", breakdown.missingSkills());
        item.put("explanation", breakdown.explanation());
        item.put("alreadyApplied", existing != null);
        item.put("applicationId", existing == null ? null : existing.getId());
        item.put("currentRound", existing == null ? "Not started" : roundLabel(existing.getStatus()));
        item.put("summary", candidate.getSummary());
        return item;
    }

    private List<String> extractSkills(String text) {
        String normalizedText = " " + skillNormalizer.normalize(text) + " ";
        List<String> skills = new ArrayList<>();
        for (String skill : SKILL_DICTIONARY) {
            String needle = " " + skillNormalizer.normalize(skill) + " ";
            if (normalizedText.contains(needle) || normalizedText.contains(skillNormalizer.normalize(skill) + ",") || normalizedText.contains(skillNormalizer.normalize(skill) + ".")) {
                skills.add(prettySkill(skill));
            }
        }
        return skills;
    }

    private BigDecimal extractExperience(String text) {
        Matcher matcher = EXPERIENCE.matcher(text);
        if (matcher.find()) {
            return new BigDecimal(matcher.group(1));
        }
        return BigDecimal.valueOf(2);
    }

    private String prettySkill(String skill) {
        return switch (skillNormalizer.normalize(skill)) {
            case "spring boot" -> "Spring Boot";
            case "sql" -> "SQL";
            case "html" -> "HTML";
            case "css" -> "CSS";
            case "aws" -> "AWS";
            case "node.js" -> "Node.js";
            case "ui design" -> "UI Design";
            default -> skillNormalizer.displayName(skill);
        };
    }

    private String roundLabel(String status) {
        return switch (status == null ? "" : status) {
            case "APPLIED" -> "Applied";
            case "SCREENING" -> "Initial screen";
            case "SHORTLISTED" -> "Shortlisted";
            case "INTERVIEW" -> "Interview";
            case "SELECTED" -> "Selected";
            case "REJECTED" -> "Rejected";
            case "WITHDRAWN" -> "Withdrawn";
            default -> status;
        };
    }
}
