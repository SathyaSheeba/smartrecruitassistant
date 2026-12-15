package com.smartrecruitassistant.repository;

import com.smartrecruitassistant.entity.Application;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRepository extends JpaRepository<Application, Long> {
    boolean existsByCandidateIdAndJobId(Long candidateId, Long jobId);
    Optional<Application> findByCandidateIdAndJobId(Long candidateId, Long jobId);
    List<Application> findByJobId(Long jobId);
    List<Application> findByCandidateId(Long candidateId);
    List<Application> findByStatus(String status);
    long countByStatus(String status);
}
