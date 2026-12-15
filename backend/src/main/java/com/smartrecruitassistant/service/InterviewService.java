package com.smartrecruitassistant.service;

import com.smartrecruitassistant.dto.InterviewFeedbackRequest;
import com.smartrecruitassistant.dto.InterviewRequest;
import com.smartrecruitassistant.dto.InterviewResponse;
import com.smartrecruitassistant.entity.Application;
import com.smartrecruitassistant.entity.Interview;
import com.smartrecruitassistant.exception.ApiException;
import com.smartrecruitassistant.repository.InterviewRepository;
import com.smartrecruitassistant.security.CurrentUserService;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InterviewService {

    private final InterviewRepository interviewRepository;
    private final ApplicationService applicationService;
    private final CurrentUserService currentUserService;
    private final ActivityService activityService;
    private final ModelRefreshPublisher modelRefreshPublisher;

    public InterviewService(
            InterviewRepository interviewRepository,
            ApplicationService applicationService,
            CurrentUserService currentUserService,
            ActivityService activityService,
            ModelRefreshPublisher modelRefreshPublisher
    ) {
        this.interviewRepository = interviewRepository;
        this.applicationService = applicationService;
        this.currentUserService = currentUserService;
        this.activityService = activityService;
        this.modelRefreshPublisher = modelRefreshPublisher;
    }

    @Transactional
    public InterviewResponse schedule(Long applicationId, InterviewRequest request) {
        Application application = applicationService.require(applicationId);
        Interview interview = new Interview();
        interview.setApplication(application);
        interview.setInterviewerName(request.interviewerName());
        interview.setScheduledAt(request.scheduledAt());
        interview.setDurationMinutes(request.durationMinutes() == null ? 60 : request.durationMinutes());
        interview.setMode(request.mode() == null ? "VIDEO" : request.mode());
        interview.setRoundName(request.roundName() == null || request.roundName().isBlank() ? "TECHNICAL" : request.roundName());
        interview.setStatus("SCHEDULED");
        Interview saved = interviewRepository.save(interview);
        applicationService.updateStatus(applicationId, new com.smartrecruitassistant.dto.StatusUpdateRequest("INTERVIEW", "Interview scheduled", null));
        activityService.record(currentUserService.requireCurrentUser(), application.getCandidate(), application, "INTERVIEW_SCHEDULED",
                "Interview scheduled with " + request.interviewerName());
        modelRefreshPublisher.dataChanged("interview-scheduled");
        return toResponse(saved);
    }

    @Transactional
    public InterviewResponse reschedule(Long id, InterviewRequest request) {
        Interview interview = require(id);
        if ("CANCELLED".equals(interview.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cancelled interviews cannot be rescheduled");
        }
        interview.setInterviewerName(request.interviewerName());
        interview.setScheduledAt(request.scheduledAt());
        if (request.durationMinutes() != null) {
            interview.setDurationMinutes(request.durationMinutes());
        }
        if (request.mode() != null) {
            interview.setMode(request.mode());
        }
        interview.setStatus("SCHEDULED");
        Interview saved = interviewRepository.save(interview);
        modelRefreshPublisher.dataChanged("interview-rescheduled");
        return toResponse(saved);
    }

    @Transactional
    public InterviewResponse cancel(Long id) {
        Interview interview = require(id);
        interview.setStatus("CANCELLED");
        Interview saved = interviewRepository.save(interview);
        modelRefreshPublisher.dataChanged("interview-cancelled");
        return toResponse(saved);
    }

    @Transactional
    public InterviewResponse feedback(Long id, InterviewFeedbackRequest request) {
        Interview interview = require(id);
        interview.setFeedback(request.feedback());
        interview.setRating(request.rating());
        interview.setStatus("COMPLETED");
        Interview saved = interviewRepository.save(interview);
        modelRefreshPublisher.dataChanged("interview-completed");
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<InterviewResponse> list() {
        return interviewRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<InterviewResponse> upcoming() {
        return interviewRepository.findByStatusOrderByScheduledAtAsc("SCHEDULED").stream()
                .filter(interview -> interview.getScheduledAt().isAfter(Instant.now().minusSeconds(3600)))
                .map(this::toResponse)
                .toList();
    }

    private Interview require(Long id) {
        return interviewRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Interview not found"));
    }

    public InterviewResponse toResponse(Interview interview) {
        return new InterviewResponse(
                interview.getId(),
                interview.getApplication().getId(),
                interview.getApplication().getCandidate().getFullName(),
                interview.getApplication().getJob().getTitle(),
                interview.getInterviewerName(),
                interview.getScheduledAt(),
                interview.getDurationMinutes(),
                interview.getMode(),
                interview.getRoundName(),
                interview.getStatus(),
                interview.getFeedback(),
                interview.getRating()
        );
    }
}
