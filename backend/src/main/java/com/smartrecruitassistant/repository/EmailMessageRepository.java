package com.smartrecruitassistant.repository;

import com.smartrecruitassistant.entity.EmailMessage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailMessageRepository extends JpaRepository<EmailMessage, Long> {
    List<EmailMessage> findAllByOrderByCreatedAtDesc();
    List<EmailMessage> findByJobIdOrderByCreatedAtDesc(Long jobId);
    Optional<EmailMessage> findFirstByApplicationIdAndEmailTypeAndStatusOrderByCreatedAtDesc(
            Long applicationId, String emailType, String status);
    boolean existsByApplicationIdAndEmailTypeAndStatus(Long applicationId, String emailType, String status);
    long countByStatus(String status);
    long countByJobIdAndEmailTypeAndStatus(Long jobId, String emailType, String status);
}
