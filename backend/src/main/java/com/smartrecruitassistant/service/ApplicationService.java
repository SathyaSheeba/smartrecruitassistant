package com.smartrecruitassistant.service;

import com.smartrecruitassistant.dto.ApplicationRequest;
import com.smartrecruitassistant.dto.ApplicationResponse;
import com.smartrecruitassistant.dto.StatusUpdateRequest;
import com.smartrecruitassistant.entity.Application;
import com.smartrecruitassistant.entity.ApplicationStatusHistory;
import com.smartrecruitassistant.entity.Candidate;
import com.smartrecruitassistant.entity.JobOpening;
import com.smartrecruitassistant.entity.UserAccount;
import com.smartrecruitassistant.exception.ApiException;
import com.smartrecruitassistant.repository.ApplicationRepository;
import com.smartrecruitassistant.repository.ApplicationStatusHistoryRepository;
import com.smartrecruitassistant.security.CurrentUserService;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApplicationService {

    private static final Set<String> STATUSES = Set.of(
            "APPLIED", "SCREENING", "SHORTLISTED", "INTERVIEW", "SELECTED", "REJECTED", "WITHDRAWN"
    );
    private static final Set<String> POSITIVE = Set.of("SHORTLISTED", "INTERVIEW", "SELECTED");

    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository historyRepository;
    private final CandidateService candidateService;
    private final JobService jobService;
    private final CurrentUserService currentUserService;
    private final ActivityService activityService;
    private final MatchingService matchingService;
    private final ModelRefreshPublisher modelRefreshPublisher;

    public ApplicationService(
            ApplicationRepository applicationRepository,
            ApplicationStatusHistoryRepository historyRepository,
            CandidateService candidateService,
            JobService jobService,
            CurrentUserService currentUserService,
            ActivityService activityService,
            MatchingService matchingService,
            ModelRefreshPublisher modelRefreshPublisher
    ) {
        this.applicationRepository = applicationRepository;
        this.historyRepository = historyRepository;
        this.candidateService = candidateService;
        this.jobService = jobService;
        this.currentUserService = currentUserService;
        this.activityService = activityService;
        this.matchingService = matchingService;
        this.modelRefreshPublisher = modelRefreshPublisher;
    }

    @Transactional
    public ApplicationResponse create(ApplicationRequest request) {
        Candidate candidate = candidateService.requireActive(request.candidateId());
        JobOpening job = jobService.require(request.jobId());
        if (!"OPEN".equals(job.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Applications can be created only for open jobs");
        }
        if (!candidate.isConsentToContact()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Candidate has not given consent to be contacted");
        }
        if (applicationRepository.existsByCandidateIdAndJobId(candidate.getId(), job.getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "This candidate already has an application for the selected job");
        }
        Application application = new Application();
        application.setCandidate(candidate);
        application.setJob(job);
        application.setStatus("SCREENING");
        application.setSource(request.source() == null ? "RECRUITER" : request.source());
        Application saved = applicationRepository.save(application);
        recordHistory(saved, null, "SCREENING", "Application created from matching review");
        activityService.record(currentUserService.requireCurrentUser(), candidate, saved, "APPLICATION_CREATED",
                candidate.getFullName() + " moved to screening for " + job.getTitle());
        modelRefreshPublisher.dataChanged("application-created");
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> list(String status) {
        List<Application> applications = status == null || status.isBlank()
                ? applicationRepository.findAll()
                : applicationRepository.findByStatus(status);
        return applications.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ApplicationResponse get(Long id) {
        return toResponse(require(id));
    }

    @Transactional
    public ApplicationResponse updateStatus(Long id, StatusUpdateRequest request) {
        if (!STATUSES.contains(request.status())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported application status");
        }
        Application application = require(id);
        String previous = application.getStatus();
        application.setStatus(request.status());
        application.setDecisionNotes(request.notes());
        if ("REJECTED".equals(request.status())) {
            application.setRejectionReason(request.rejectionReason());
        }
        Application saved = applicationRepository.save(application);
        recordHistory(saved, previous, request.status(), request.notes());
        if (POSITIVE.contains(request.status()) || "REJECTED".equals(request.status())) {
            matchingService.recordFeedback(saved, POSITIVE.contains(request.status()));
        }
        activityService.record(currentUserService.requireCurrentUser(), saved.getCandidate(), saved, "STATUS_CHANGED",
                saved.getCandidate().getFullName() + " moved from " + previous + " to " + request.status());
        modelRefreshPublisher.dataChanged("application-status-" + request.status());
        return toResponse(saved);
    }

    public Application require(Long id) {
        return applicationRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Application not found"));
    }

    public ApplicationResponse toResponse(Application application) {
        return new ApplicationResponse(
                application.getId(),
                application.getCandidate().getId(),
                application.getCandidate().getFullName(),
                application.getCandidate().getEmail(),
                application.getJob().getId(),
                application.getJob().getTitle(),
                application.getStatus(),
                application.getSource(),
                application.getDecisionNotes(),
                application.getRejectionReason(),
                application.getAppliedAt(),
                application.getUpdatedAt()
        );
    }

    private void recordHistory(Application application, String from, String to, String notes) {
        UserAccount user = currentUserService.requireCurrentUser();
        ApplicationStatusHistory history = new ApplicationStatusHistory();
        history.setApplication(application);
        history.setFromStatus(from);
        history.setToStatus(to);
        history.setChangedBy(user);
        history.setNotes(notes);
        historyRepository.save(history);
    }
}
