package com.smartrecruitassistant.service;

import com.smartrecruitassistant.dto.DashboardSummary;
import com.smartrecruitassistant.dto.MatchResponse;
import com.smartrecruitassistant.entity.Activity;
import com.smartrecruitassistant.entity.JobOpening;
import com.smartrecruitassistant.repository.ActivityRepository;
import com.smartrecruitassistant.repository.ApplicationRepository;
import com.smartrecruitassistant.repository.CandidateRepository;
import com.smartrecruitassistant.repository.FollowUpRepository;
import com.smartrecruitassistant.repository.InterviewRepository;
import com.smartrecruitassistant.repository.JobOpeningRepository;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private final CandidateRepository candidateRepository;
    private final JobOpeningRepository jobOpeningRepository;
    private final ApplicationRepository applicationRepository;
    private final InterviewRepository interviewRepository;
    private final FollowUpRepository followUpRepository;
    private final ActivityRepository activityRepository;
    private final MatchingService matchingService;
    private final InterviewService interviewService;

    public DashboardService(
            CandidateRepository candidateRepository,
            JobOpeningRepository jobOpeningRepository,
            ApplicationRepository applicationRepository,
            InterviewRepository interviewRepository,
            FollowUpRepository followUpRepository,
            ActivityRepository activityRepository,
            MatchingService matchingService,
            InterviewService interviewService
    ) {
        this.candidateRepository = candidateRepository;
        this.jobOpeningRepository = jobOpeningRepository;
        this.applicationRepository = applicationRepository;
        this.interviewRepository = interviewRepository;
        this.followUpRepository = followUpRepository;
        this.activityRepository = activityRepository;
        this.matchingService = matchingService;
        this.interviewService = interviewService;
    }

    @Transactional(readOnly = true)
    public DashboardSummary summary() {
        return new DashboardSummary(
                candidateRepository.countByActiveTrue(),
                jobOpeningRepository.countByStatus("OPEN"),
                applicationRepository.count(),
                applicationRepository.countByStatus("SHORTLISTED") + applicationRepository.countByStatus("INTERVIEW")
                        + applicationRepository.countByStatus("SELECTED"),
                interviewRepository.countByStatus("SCHEDULED"),
                applicationRepository.countByStatus("SELECTED"),
                followUpRepository.countByStatus("PENDING"),
                followUpRepository.countByStatusAndDueAtBefore("PENDING", Instant.now())
        );
    }

    @Transactional
    public Map<String, Object> insights() {
        DashboardSummary summary = summary();
        JobOpening latestJob = jobOpeningRepository.findFirstByStatusOrderByCreatedAtDesc("OPEN");
        List<MatchResponse> topCandidates = latestJob == null
                ? List.of()
                : matchingService.matchJob(latestJob.getId(), false).stream().limit(3).toList();

        Map<String, Long> funnel = new LinkedHashMap<>();
        funnel.put("applications", applicationRepository.count());
        funnel.put("screening", applicationRepository.countByStatus("SCREENING"));
        funnel.put("shortlisted", applicationRepository.countByStatus("SHORTLISTED"));
        funnel.put("interview", applicationRepository.countByStatus("INTERVIEW"));
        funnel.put("selected", applicationRepository.countByStatus("SELECTED"));

        long shortlistedReached = applicationRepository.countByStatus("SHORTLISTED")
                + applicationRepository.countByStatus("INTERVIEW")
                + applicationRepository.countByStatus("SELECTED");
        long interviewReached = applicationRepository.countByStatus("INTERVIEW")
                + applicationRepository.countByStatus("SELECTED");
        double drop = shortlistedReached == 0 ? 0 : Math.max(0, 100.0 - (interviewReached * 100.0 / shortlistedReached));

        List<Map<String, Object>> activities = activityRepository.findTop20ByOrderByCreatedAtDesc().stream()
                .map(this::activityMap)
                .toList();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("summary", summary);
        body.put("focusJobId", latestJob == null ? null : latestJob.getId());
        body.put("focusJobTitle", latestJob == null ? null : latestJob.getTitle());
        body.put("topCandidates", topCandidates);
        body.put("funnel", funnel);
        body.put("dropOff", Map.of(
                "from", "shortlisted",
                "to", "interview",
                "dropPercent", Math.round(drop),
                "explanation", "The largest visible pipeline drop is from shortlisted profiles to scheduled interviews. Review follow-ups and interviewer availability before adding new sourcing volume."
        ));
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Instant weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant weekEnd = weekStart.plusSeconds(7 * 24 * 60 * 60);
        body.put("interviewedThisWeek", interviewRepository.findByScheduledAtBetweenOrderByScheduledAtAsc(weekStart, weekEnd).size());
        body.put("upcomingInterviews", interviewService.upcoming());
        body.put("recentActivity", activities);
        body.put("recruitmentStatus", Map.of(
                "screened", applicationRepository.countByStatus("SCREENING"),
                "interviewed", interviewRepository.countByStatus("COMPLETED") + interviewRepository.countByStatus("SCHEDULED"),
                "selected", applicationRepository.countByStatus("SELECTED"),
                "rejected", applicationRepository.countByStatus("REJECTED")
        ));
        return body;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> analytics() {
        Map<String, Long> sources = new LinkedHashMap<>();
        applicationRepository.findAll().forEach(application ->
                sources.merge(application.getSource(), 1L, Long::sum));
        return Map.of(
                "summary", summary(),
                "sources", sources,
                "selected", applicationRepository.countByStatus("SELECTED"),
                "rejected", applicationRepository.countByStatus("REJECTED"),
                "withdrawn", applicationRepository.countByStatus("WITHDRAWN"),
                "feedbackRows", 0
        );
    }

    private Map<String, Object> activityMap(Activity activity) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", activity.getId());
        item.put("type", activity.getActivityType());
        item.put("message", activity.getMessage());
        item.put("createdAt", activity.getCreatedAt());
        return item;
    }
}
