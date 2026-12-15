package com.smartrecruitassistant;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.smartrecruitassistant.entity.FollowUp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;

class FollowUpOverdueTest {

    @Test
    void pendingFollowUpInThePastIsOverdue() {
        FollowUp followUp = new FollowUp();
        followUp.setStatus("PENDING");
        followUp.setDueAt(Instant.now().minus(2, ChronoUnit.DAYS));
        assertTrue(followUp.isOverdue());
    }
}
