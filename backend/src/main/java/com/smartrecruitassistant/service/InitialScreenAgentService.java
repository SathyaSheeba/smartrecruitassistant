package com.smartrecruitassistant.service;

import com.smartrecruitassistant.entity.Application;
import com.smartrecruitassistant.entity.Candidate;
import com.smartrecruitassistant.entity.InitialScreenQuestion;
import com.smartrecruitassistant.entity.InitialScreenSession;
import com.smartrecruitassistant.entity.Interview;
import com.smartrecruitassistant.entity.JobOpening;
import com.smartrecruitassistant.entity.JobSkill;
import com.smartrecruitassistant.exception.ApiException;
import com.smartrecruitassistant.repository.ApplicationRepository;
import com.smartrecruitassistant.repository.InitialScreenQuestionRepository;
import com.smartrecruitassistant.repository.InitialScreenSessionRepository;
import com.smartrecruitassistant.repository.InterviewRepository;
import com.smartrecruitassistant.security.CurrentUserService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InitialScreenAgentService {

    private final InitialScreenSessionRepository sessionRepository;
    private final InitialScreenQuestionRepository questionRepository;
    private final ApplicationRepository applicationRepository;
    private final InterviewRepository interviewRepository;
    private final JobService jobService;
    private final CandidateService candidateService;
    private final CurrentUserService currentUserService;
    private final ActivityService activityService;
    private final ModelRefreshPublisher modelRefreshPublisher;

    public InitialScreenAgentService(
            InitialScreenSessionRepository sessionRepository,
            InitialScreenQuestionRepository questionRepository,
            ApplicationRepository applicationRepository,
            InterviewRepository interviewRepository,
            JobService jobService,
            CandidateService candidateService,
            CurrentUserService currentUserService,
            ActivityService activityService,
            ModelRefreshPublisher modelRefreshPublisher
    ) {
        this.sessionRepository = sessionRepository;
        this.questionRepository = questionRepository;
        this.applicationRepository = applicationRepository;
        this.interviewRepository = interviewRepository;
        this.jobService = jobService;
        this.candidateService = candidateService;
        this.currentUserService = currentUserService;
        this.activityService = activityService;
        this.modelRefreshPublisher = modelRefreshPublisher;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> candidatesForJob(Long jobId) {
        JobOpening job = jobService.require(jobId);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Application application : applicationRepository.findByJobId(job.getId())) {
            if (!"SCREENING".equals(application.getStatus())) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("applicationId", application.getId());
            row.put("candidateId", application.getCandidate().getId());
            row.put("candidateName", application.getCandidate().getFullName());
            row.put("email", application.getCandidate().getEmail());
            row.put("status", application.getStatus());
            sessionRepository.findFirstByApplicationIdOrderByUpdatedAtDesc(application.getId()).ifPresent(session -> {
                row.put("sessionId", session.getId());
                row.put("sessionStatus", session.getStatus());
                row.put("overallScore", session.getOverallScore());
                row.put("recommendation", session.getRecommendation());
            });
            rows.add(row);
        }
        return rows;
    }

    @Transactional
    public Map<String, Object> start(Long jobId, Long candidateId) {
        JobOpening job = jobService.require(jobId);
        Candidate candidate = candidateService.requireActive(candidateId);
        Application application = applicationRepository.findByCandidateIdAndJobId(candidateId, jobId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Start the initial screen for this candidate before the interview"));
        if (!"SCREENING".equals(application.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Initial screen interview is only for candidates in screening");
        }
        InitialScreenSession session = sessionRepository.findFirstByApplicationIdOrderByUpdatedAtDesc(application.getId())
                .filter(existing -> !"EVALUATED".equals(existing.getStatus()))
                .orElseGet(() -> createSession(application, candidate, job));
        return toResponse(session);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> get(Long sessionId) {
        return toResponse(require(sessionId));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> forCandidate(Long candidateId) {
        candidateService.requireActiveOrAny(candidateId);
        return sessionRepository.findByCandidateIdOrderByUpdatedAtDesc(candidateId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public Map<String, Object> answer(Long sessionId, int questionIndex, String answerText) {
        InitialScreenSession session = require(sessionId);
        if ("EVALUATED".equals(session.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This initial screen interview is already evaluated");
        }
        if (answerText == null || answerText.trim().length() < 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Type a fuller answer before saving");
        }
        InitialScreenQuestion question = questionRepository.findBySessionIdAndQuestionIndex(sessionId, questionIndex)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question not found"));
        question.setAnswerText(answerText.trim());
        question.setAnsweredAt(Instant.now());
        questionRepository.save(question);
        session.setStatus("IN_PROGRESS");
        sessionRepository.save(session);
        return toResponse(session);
    }

    @Transactional
    public Map<String, Object> evaluate(Long sessionId) {
        InitialScreenSession session = require(sessionId);
        List<InitialScreenQuestion> questions = questionRepository.findBySessionIdOrderByQuestionIndexAsc(sessionId);
        if (questions.stream().anyMatch(question -> question.getAnswerText() == null || question.getAnswerText().isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Answer every interview question before evaluation");
        }
        int total = 0;
        for (InitialScreenQuestion question : questions) {
            Map<String, Object> scored = scoreAnswer(session, question);
            question.setScore((Integer) scored.get("score"));
            question.setEvaluation(String.valueOf(scored.get("evaluation")));
            questionRepository.save(question);
            total += question.getScore();
        }
        int overall = Math.round(total / (float) questions.size());
        String recommendation = overall >= 75 ? "STRONG" : overall >= 55 ? "REVIEW" : "WEAK";
        String summary = session.getCandidate().getFullName() + " scored " + overall
                + "/100 on the " + session.getJob().getTitle()
                + " initial screen. Recommendation: " + recommendation
                + ". Recruiter still decides the next hiring step.";
        session.setOverallScore(overall);
        session.setRecommendation(recommendation);
        session.setSummary(summary);
        session.setStatus("EVALUATED");
        sessionRepository.save(session);
        updateCandidate(session, questions);
        return toResponse(session);
    }

    private InitialScreenSession createSession(Application application, Candidate candidate, JobOpening job) {
        InitialScreenSession session = new InitialScreenSession();
        session.setApplication(application);
        session.setCandidate(candidate);
        session.setJob(job);
        session.setStatus("READY");
        session.setCreatedBy(currentUserService.requireCurrentUser());
        InitialScreenSession saved = sessionRepository.save(session);
        List<String> skills = requiredSkills(job);
        List<String> prompts = new ArrayList<>();
        prompts.add("Walk through a recent project where you used " + skills.get(0) + " for a " + job.getTitle() + " role.");
        if (skills.size() > 1) {
            prompts.add("How have you used " + skills.get(1) + " with " + skills.get(0) + " in production?");
        } else {
            prompts.add("Which parts of this job description match your strongest experience?");
        }
        prompts.add("This role asks for " + job.getMinExperience() + "+ years. Describe the closest matching experience and the result you delivered.");
        prompts.add("What would you check first in the first 30 days of this " + job.getTitle() + " role?");
        int index = 0;
        for (String prompt : prompts) {
            InitialScreenQuestion question = new InitialScreenQuestion();
            question.setSession(saved);
            question.setQuestionIndex(index);
            question.setSkillName(skills.get(Math.min(index, skills.size() - 1)));
            question.setPrompt(prompt);
            questionRepository.save(question);
            index++;
        }
        return saved;
    }

    private Map<String, Object> scoreAnswer(InitialScreenSession session, InitialScreenQuestion question) {
        String answer = question.getAnswerText().toLowerCase(Locale.ROOT);
        String skill = question.getSkillName() == null ? "" : question.getSkillName().toLowerCase(Locale.ROOT);
        int score = 35;
        List<String> notes = new ArrayList<>();
        if (answer.length() >= 80) {
            score += 15;
            notes.add("The answer is detailed enough for a first screen.");
        } else {
            notes.add("The answer is short. Ask for a concrete example.");
        }
        if (!skill.isBlank() && answer.contains(skill)) {
            score += 20;
            notes.add("The answer names the JD skill " + question.getSkillName() + ".");
        } else {
            notes.add("The answer does not clearly mention " + question.getSkillName() + ".");
        }
        if (containsAny(answer, "project", "built", "implemented", "designed", "delivered", "owned", "led")) {
            score += 15;
            notes.add("The candidate described hands-on work.");
        }
        if (containsAny(answer, "result", "reduced", "improved", "users", "latency", "quality", "percent", "%")) {
            score += 10;
            notes.add("The answer includes an outcome or result.");
        }
        if (session.getCandidate().getSkills().stream().anyMatch(item -> answer.contains(item.getName().toLowerCase(Locale.ROOT)))) {
            score += 5;
        }
        score = Math.max(0, Math.min(100, score));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("score", score);
        body.put("evaluation", String.join(" ", notes));
        return body;
    }

    private void updateCandidate(InitialScreenSession session, List<InitialScreenQuestion> questions) {
        Candidate candidate = session.getCandidate();
        String marker = "Initial screen for " + session.getJob().getTitle() + ":";
        String note = marker + " " + session.getSummary();
        String current = candidate.getSummary() == null ? "" : candidate.getSummary();
        if (current.contains(marker)) {
            candidate.setSummary(current.replaceAll("Initial screen for " + java.util.regex.Pattern.quote(session.getJob().getTitle()) + ":.*", note).trim());
        } else {
            candidate.setSummary((current.isBlank() ? note : current.trim() + " " + note).trim());
        }
        candidate.setLastActivityAt(Instant.now());

        Application application = session.getApplication();
        application.setDecisionNotes(session.getSummary());

        Interview interview = interviewRepository.findByApplicationId(application.getId()).stream()
                .filter(item -> "INITIAL_SCREEN".equals(item.getRoundName()))
                .findFirst()
                .orElseGet(Interview::new);
        interview.setApplication(application);
        interview.setInterviewerName("Initial Screen Agent");
        interview.setScheduledAt(Instant.now());
        interview.setDurationMinutes(30);
        interview.setMode("TYPED");
        interview.setRoundName("INITIAL_SCREEN");
        interview.setStatus("COMPLETED");
        interview.setFeedback(session.getSummary() + " " + questions.stream()
                .map(question -> "Q" + (question.getQuestionIndex() + 1) + " " + question.getScore() + "/100")
                .reduce((left, right) -> left + "; " + right)
                .orElse(""));
        interview.setRating(Math.max(1, Math.min(5, Math.round(session.getOverallScore() / 20f))));
        interviewRepository.save(interview);

        activityService.record(currentUserService.requireCurrentUser(), candidate, application, "INITIAL_SCREEN_EVALUATED",
                candidate.getFullName() + " completed the typed initial screen for " + session.getJob().getTitle());
        modelRefreshPublisher.dataChanged("initial-screen-evaluated");
    }

    private List<String> requiredSkills(JobOpening job) {
        List<String> skills = job.getJobSkills().stream()
                .filter(JobSkill::isRequired)
                .map(item -> item.getSkill().getName())
                .toList();
        return skills.isEmpty() ? List.of("the required role skills") : skills;
    }

    private boolean containsAny(String text, String... needles) {
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private InitialScreenSession require(Long id) {
        return sessionRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Initial screen session not found"));
    }

    private Map<String, Object> toResponse(InitialScreenSession session) {
        List<InitialScreenQuestion> questions = questionRepository.findBySessionIdOrderByQuestionIndexAsc(session.getId());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", session.getId());
        body.put("applicationId", session.getApplication().getId());
        body.put("candidateId", session.getCandidate().getId());
        body.put("candidateName", session.getCandidate().getFullName());
        body.put("candidateSummary", session.getCandidate().getSummary());
        body.put("jobId", session.getJob().getId());
        body.put("jobTitle", session.getJob().getTitle());
        body.put("status", session.getStatus());
        body.put("overallScore", session.getOverallScore());
        body.put("recommendation", session.getRecommendation());
        body.put("summary", session.getSummary());
        body.put("answeredCount", questions.stream().filter(question -> question.getAnswerText() != null && !question.getAnswerText().isBlank()).count());
        body.put("questionCount", questions.size());
        body.put("questions", questions.stream().map(question -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("index", question.getQuestionIndex());
            row.put("skill", question.getSkillName());
            row.put("prompt", question.getPrompt());
            row.put("answer", question.getAnswerText());
            row.put("score", question.getScore());
            row.put("evaluation", question.getEvaluation());
            return row;
        }).toList());
        body.put("note", "The agent scores typed answers against the job and JD. A recruiter still decides shortlist or reject.");
        return body;
    }
}
