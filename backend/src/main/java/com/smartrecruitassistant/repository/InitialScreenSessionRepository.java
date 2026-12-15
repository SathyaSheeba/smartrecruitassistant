package com.smartrecruitassistant.repository;

import com.smartrecruitassistant.entity.InitialScreenSession;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InitialScreenSessionRepository extends JpaRepository<InitialScreenSession, Long> {
    List<InitialScreenSession> findByCandidateIdOrderByUpdatedAtDesc(Long candidateId);
    Optional<InitialScreenSession> findFirstByApplicationIdOrderByUpdatedAtDesc(Long applicationId);
    List<InitialScreenSession> findByJobIdOrderByUpdatedAtDesc(Long jobId);
}
