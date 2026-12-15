package com.smartrecruitassistant.repository;

import com.smartrecruitassistant.entity.MatchFeedback;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchFeedbackRepository extends JpaRepository<MatchFeedback, Long> {
    long countByShortlisted(int shortlisted);
}
