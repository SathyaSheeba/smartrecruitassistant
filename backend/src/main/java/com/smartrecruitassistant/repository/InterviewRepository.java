package com.smartrecruitassistant.repository;

import com.smartrecruitassistant.entity.Interview;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InterviewRepository extends JpaRepository<Interview, Long> {
    List<Interview> findByApplicationId(Long applicationId);
    List<Interview> findByStatusOrderByScheduledAtAsc(String status);
    List<Interview> findByScheduledAtBetweenOrderByScheduledAtAsc(Instant start, Instant end);
    long countByStatus(String status);
    long countByApplicationCandidateId(Long candidateId);
}
