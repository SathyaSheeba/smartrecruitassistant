package com.smartrecruitassistant.repository;

import com.smartrecruitassistant.entity.FollowUp;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FollowUpRepository extends JpaRepository<FollowUp, Long> {
    List<FollowUp> findByStatusOrderByDueAtAsc(String status);
    List<FollowUp> findAllByOrderByDueAtAsc();
    long countByStatus(String status);
    long countByStatusAndDueAtBefore(String status, Instant dueAt);
}
