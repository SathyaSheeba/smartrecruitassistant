package com.smartrecruitassistant.repository;

import com.smartrecruitassistant.entity.MatchResult;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchResultRepository extends JpaRepository<MatchResult, Long> {
    List<MatchResult> findByJobIdOrderByFinalScoreDesc(Long jobId);
    void deleteByJobId(Long jobId);
}
