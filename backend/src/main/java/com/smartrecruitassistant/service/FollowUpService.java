package com.smartrecruitassistant.service;

import com.smartrecruitassistant.dto.FollowUpRequest;
import com.smartrecruitassistant.dto.FollowUpResponse;
import com.smartrecruitassistant.entity.Application;
import com.smartrecruitassistant.entity.Candidate;
import com.smartrecruitassistant.entity.FollowUp;
import com.smartrecruitassistant.entity.UserAccount;
import com.smartrecruitassistant.exception.ApiException;
import com.smartrecruitassistant.repository.FollowUpRepository;
import com.smartrecruitassistant.repository.UserAccountRepository;
import com.smartrecruitassistant.security.CurrentUserService;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FollowUpService {

    private final FollowUpRepository followUpRepository;
    private final CandidateService candidateService;
    private final ApplicationService applicationService;
    private final UserAccountRepository userAccountRepository;
    private final CurrentUserService currentUserService;
    private final ActivityService activityService;

    public FollowUpService(
            FollowUpRepository followUpRepository,
            CandidateService candidateService,
            ApplicationService applicationService,
            UserAccountRepository userAccountRepository,
            CurrentUserService currentUserService,
            ActivityService activityService
    ) {
        this.followUpRepository = followUpRepository;
        this.candidateService = candidateService;
        this.applicationService = applicationService;
        this.userAccountRepository = userAccountRepository;
        this.currentUserService = currentUserService;
        this.activityService = activityService;
    }

    @Transactional
    public FollowUpResponse create(FollowUpRequest request) {
        Candidate candidate = candidateService.requireActive(request.candidateId());
        UserAccount assignee = request.assignedTo() == null
                ? currentUserService.requireCurrentUser()
                : userAccountRepository.findById(request.assignedTo())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Assigned recruiter not found"));
        FollowUp followUp = new FollowUp();
        followUp.setCandidate(candidate);
        if (request.applicationId() != null) {
            Application application = applicationService.require(request.applicationId());
            followUp.setApplication(application);
        }
        followUp.setAssignedTo(assignee);
        followUp.setTitle(request.title());
        followUp.setNotes(request.notes());
        followUp.setDueAt(request.dueAt());
        followUp.setStatus("PENDING");
        FollowUp saved = followUpRepository.save(followUp);
        activityService.record(currentUserService.requireCurrentUser(), candidate, followUp.getApplication(), "FOLLOW_UP_CREATED",
                "Follow-up created: " + request.title());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<FollowUpResponse> list(String status) {
        List<FollowUp> items = status == null || status.isBlank()
                ? followUpRepository.findAllByOrderByDueAtAsc()
                : followUpRepository.findByStatusOrderByDueAtAsc(status);
        return items.stream().map(this::toResponse).toList();
    }

    @Transactional
    public FollowUpResponse complete(Long id) {
        FollowUp followUp = followUpRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Follow-up not found"));
        followUp.setStatus("COMPLETED");
        followUp.setCompletedAt(Instant.now());
        return toResponse(followUpRepository.save(followUp));
    }

    public FollowUpResponse toResponse(FollowUp followUp) {
        return new FollowUpResponse(
                followUp.getId(),
                followUp.getCandidate().getId(),
                followUp.getCandidate().getFullName(),
                followUp.getApplication() == null ? null : followUp.getApplication().getId(),
                followUp.getAssignedTo().getFullName(),
                followUp.getTitle(),
                followUp.getNotes(),
                followUp.getDueAt(),
                followUp.getStatus(),
                followUp.isOverdue(),
                followUp.getCompletedAt()
        );
    }
}
