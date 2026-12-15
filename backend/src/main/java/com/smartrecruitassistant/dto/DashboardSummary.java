package com.smartrecruitassistant.dto;

public record DashboardSummary(
        long totalCandidates,
        long activeJobs,
        long totalApplications,
        long shortlistedCandidates,
        long scheduledInterviews,
        long selectedCandidates,
        long pendingFollowUps,
        long overdueFollowUps
) {
}
