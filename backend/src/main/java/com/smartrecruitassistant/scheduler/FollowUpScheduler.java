package com.smartrecruitassistant.scheduler;

import com.smartrecruitassistant.repository.FollowUpRepository;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class FollowUpScheduler {

    private static final Logger log = LoggerFactory.getLogger(FollowUpScheduler.class);
    private final FollowUpRepository followUpRepository;

    public FollowUpScheduler(FollowUpRepository followUpRepository) {
        this.followUpRepository = followUpRepository;
    }

    @Scheduled(fixedDelay = 300000)
    public void logOverdueFollowUps() {
        long overdue = followUpRepository.countByStatusAndDueAtBefore("PENDING", Instant.now());
        if (overdue > 0) {
            log.info("There are {} overdue follow-up tasks waiting for recruiter action", overdue);
        }
    }
}
