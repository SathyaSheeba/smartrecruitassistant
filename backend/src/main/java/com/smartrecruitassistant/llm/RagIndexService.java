package com.smartrecruitassistant.llm;

import com.smartrecruitassistant.config.LlmProperties;
import com.smartrecruitassistant.dto.CandidateJourneyResponse;
import com.smartrecruitassistant.dto.DashboardSummary;
import com.smartrecruitassistant.entity.Application;
import com.smartrecruitassistant.entity.Candidate;
import com.smartrecruitassistant.entity.Interview;
import com.smartrecruitassistant.entity.JobOpening;
import com.smartrecruitassistant.ml.RecruitmentDataChanged;
import com.smartrecruitassistant.repository.ApplicationRepository;
import com.smartrecruitassistant.repository.CandidateRepository;
import com.smartrecruitassistant.repository.InterviewRepository;
import com.smartrecruitassistant.repository.JobOpeningRepository;
import com.smartrecruitassistant.service.DashboardService;
import com.smartrecruitassistant.service.ScreeningService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
public class RagIndexService {

    private static final Logger log = LoggerFactory.getLogger(RagIndexService.class);

    private final CandidateRepository candidateRepository;
    private final JobOpeningRepository jobOpeningRepository;
    private final ApplicationRepository applicationRepository;
    private final InterviewRepository interviewRepository;
    private final DashboardService dashboardService;
    private final ScreeningService screeningService;
    private final HashedEmbeddingModel embeddingModel;
    private final LlmProperties properties;
    private final AtomicReference<List<RagDocument>> documents = new AtomicReference<>(List.of());

    public RagIndexService(
            CandidateRepository candidateRepository,
            JobOpeningRepository jobOpeningRepository,
            ApplicationRepository applicationRepository,
            InterviewRepository interviewRepository,
            DashboardService dashboardService,
            ScreeningService screeningService,
            HashedEmbeddingModel embeddingModel,
            LlmProperties properties
    ) {
        this.candidateRepository = candidateRepository;
        this.jobOpeningRepository = jobOpeningRepository;
        this.applicationRepository = applicationRepository;
        this.interviewRepository = interviewRepository;
        this.dashboardService = dashboardService;
        this.screeningService = screeningService;
        this.embeddingModel = embeddingModel;
        this.properties = properties;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        rebuild("startup");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDataChanged(RecruitmentDataChanged event) {
        rebuild(event.reason());
    }

    @Transactional(readOnly = true)
    public synchronized void rebuild(String reason) {
        List<RagDocument> next = new ArrayList<>();
        DashboardSummary summary = dashboardService.summary();
        next.add(document("pipeline", "pipeline", "Hiring pipeline summary",
                "Open jobs " + summary.activeJobs()
                        + ". Active candidates " + summary.totalCandidates()
                        + ". Applications " + summary.totalApplications()
                        + ". Shortlisted or further " + summary.shortlistedCandidates()
                        + ". Selected " + summary.selectedCandidates()
                        + ". Scheduled interviews " + summary.scheduledInterviews()
                        + ". Pending follow-ups " + summary.pendingFollowUps()
                        + ". Overdue follow-ups " + summary.overdueFollowUps() + "."));

        for (JobOpening job : jobOpeningRepository.findAll()) {
            String skills = job.getJobSkills().stream()
                    .map(skill -> (skill.isRequired() ? "required " : "preferred ") + skill.getSkill().getName())
                    .reduce((left, right) -> left + ", " + right)
                    .orElse("none");
            next.add(document("job-" + job.getId(), "job", job.getTitle(),
                    "Job " + job.getTitle()
                            + ". Status " + job.getStatus()
                            + ". Location " + nullToEmpty(job.getLocation())
                            + ". Experience " + job.getMinExperience() + " to " + job.getMaxExperience()
                            + ". Skills " + skills
                            + ". Job description: " + nullToEmpty(job.getDescription())));
        }

        for (Candidate candidate : candidateRepository.findAll()) {
            String skills = candidate.getSkills().stream().map(skill -> skill.getName()).sorted()
                    .reduce((left, right) -> left + ", " + right)
                    .orElse("none");
            String resume = candidate.getResumeText() == null ? "" : candidate.getResumeText();
            if (resume.length() > 1200) {
                resume = resume.substring(0, 1200);
            }
            next.add(document("candidate-" + candidate.getId(), "candidate", candidate.getFullName(),
                    "Candidate " + candidate.getFullName()
                            + ". Email " + candidate.getEmail()
                            + ". Location " + nullToEmpty(candidate.getLocation())
                            + ". Experience " + candidate.getExperienceYears() + " years"
                            + ". Active " + candidate.isActive()
                            + ". Consent " + candidate.isConsentToContact()
                            + ". Skills " + skills
                            + ". Summary " + nullToEmpty(candidate.getSummary())
                            + ". Resume excerpt: " + resume));
            try {
                CandidateJourneyResponse journey = screeningService.journey(candidate.getId());
                String rounds = journey.rounds().stream()
                        .map(round -> round.jobTitle() + " " + round.roundLabel() + " " + round.toStatus())
                        .reduce((left, right) -> left + "; " + right)
                        .orElse("no rounds");
                String interviews = journey.interviews().stream()
                        .map(item -> item.roundName() + " with " + item.interviewerName() + " for " + item.jobTitle() + " " + item.status())
                        .reduce((left, right) -> left + "; " + right)
                        .orElse("no interviews");
                next.add(document("journey-" + candidate.getId(), "journey", candidate.getFullName() + " hiring journey",
                        "Candidate " + candidate.getFullName()
                                + " current round " + journey.currentRound()
                                + ". Rounds: " + rounds
                                + ". Interview history: " + interviews));
            } catch (RuntimeException ex) {
                log.debug("Skipped journey document for {}", candidate.getId());
            }
        }

        for (Application application : applicationRepository.findAll()) {
            next.add(document("application-" + application.getId(), "application",
                    application.getCandidate().getFullName() + " / " + application.getJob().getTitle(),
                    "Application for " + application.getCandidate().getFullName()
                            + " to " + application.getJob().getTitle()
                            + ". Status " + application.getStatus()
                            + ". Source " + application.getSource()
                            + ". Notes " + nullToEmpty(application.getDecisionNotes())
                            + ". Rejection reason " + nullToEmpty(application.getRejectionReason())));
        }

        for (Interview interview : interviewRepository.findAll()) {
            next.add(document("interview-" + interview.getId(), "interview",
                    interview.getApplication().getCandidate().getFullName() + " interview",
                    "Interview for " + interview.getApplication().getCandidate().getFullName()
                            + " on " + interview.getApplication().getJob().getTitle()
                            + ". Round " + interview.getRoundName()
                            + ". Interviewer " + interview.getInterviewerName()
                            + ". Status " + interview.getStatus()
                            + ". Mode " + interview.getMode()
                            + ". Feedback " + nullToEmpty(interview.getFeedback())
                            + ". Rating " + interview.getRating()));
        }

        documents.set(List.copyOf(next));
        log.info("Rebuilt RAG index with {} documents after {}", next.size(), reason);
    }

    public List<RetrievedChunk> retrieve(String question) {
        float[] query = embeddingModel.embed(question);
        String lower = question.toLowerCase(Locale.ROOT);
        List<RetrievedChunk> ranked = documents.get().stream()
                .map(doc -> new RetrievedChunk(
                        doc.id(),
                        doc.sourceType(),
                        doc.title(),
                        doc.text(),
                        score(query, lower, doc)
                ))
                .sorted(Comparator.comparingDouble(RetrievedChunk::score).reversed())
                .toList();
        List<RetrievedChunk> selected = new java.util.ArrayList<>();
        ranked.stream().filter(chunk -> "pipeline".equals(chunk.sourceType())).findFirst().ifPresent(selected::add);
        for (RetrievedChunk chunk : ranked) {
            if (selected.stream().noneMatch(existing -> existing.id().equals(chunk.id()))) {
                selected.add(chunk);
            }
            if (selected.size() >= properties.getRetrieveCount()) {
                break;
            }
        }
        return selected;
    }

    public int documentCount() {
        return documents.get().size();
    }

    private double score(float[] query, String lowerQuestion, RagDocument doc) {
        double cosine = embeddingModel.cosine(query, doc.vector());
        double lexical = 0;
        String haystack = (doc.title() + " " + doc.text()).toLowerCase(Locale.ROOT);
        for (String token : lowerQuestion.split("[^a-z0-9+#.]+")) {
            if (token.length() > 2 && haystack.contains(token)) {
                lexical += 0.08;
            }
        }
        return cosine + Math.min(lexical, 0.4);
    }

    private RagDocument document(String id, String type, String title, String text) {
        return new RagDocument(id, type, title, text, embeddingModel.embed(title + " " + text));
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
