package com.smartrecruitassistant.repository;

import com.smartrecruitassistant.entity.JobOpening;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobOpeningRepository extends JpaRepository<JobOpening, Long> {
    Page<JobOpening> findByStatus(String status, Pageable pageable);
    long countByStatus(String status);
    JobOpening findFirstByStatusOrderByCreatedAtDesc(String status);
}
