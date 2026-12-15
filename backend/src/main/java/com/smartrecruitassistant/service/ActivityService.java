package com.smartrecruitassistant.service;

import com.smartrecruitassistant.entity.Activity;
import com.smartrecruitassistant.entity.Application;
import com.smartrecruitassistant.entity.Candidate;
import com.smartrecruitassistant.entity.UserAccount;
import com.smartrecruitassistant.repository.ActivityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityService {

    private final ActivityRepository activityRepository;

    public ActivityService(ActivityRepository activityRepository) {
        this.activityRepository = activityRepository;
    }

    @Transactional
    public void record(UserAccount recruiter, Candidate candidate, Application application, String type, String message) {
        Activity activity = new Activity();
        activity.setRecruiter(recruiter);
        activity.setCandidate(candidate);
        activity.setApplication(application);
        activity.setActivityType(type);
        activity.setMessage(message);
        activityRepository.save(activity);
        if (candidate != null) {
            candidate.setLastActivityAt(java.time.Instant.now());
        }
    }
}
