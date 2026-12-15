package com.smartrecruitassistant.repository;

import com.smartrecruitassistant.entity.Candidate;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CandidateRepository extends JpaRepository<Candidate, Long> {

    boolean existsByEmailIgnoreCase(String email);

    Optional<Candidate> findByEmailIgnoreCase(String email);

    @Query("""
            SELECT DISTINCT c FROM Candidate c
            LEFT JOIN c.skills s
            WHERE c.active = true
              AND (:q IS NULL OR LOWER(c.fullName) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(c.email) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(s.name) LIKE LOWER(CONCAT('%', :q, '%')))
              AND (:skill IS NULL OR LOWER(s.normalizedName) = LOWER(:skill))
              AND (:location IS NULL OR LOWER(c.location) LIKE LOWER(CONCAT('%', :location, '%')))
              AND (:availability IS NULL OR c.availability = :availability)
              AND (:minExperience IS NULL OR c.experienceYears >= :minExperience)
              AND (:maxExperience IS NULL OR c.experienceYears <= :maxExperience)
            """)
    Page<Candidate> search(
            @Param("q") String q,
            @Param("skill") String skill,
            @Param("location") String location,
            @Param("availability") String availability,
            @Param("minExperience") BigDecimal minExperience,
            @Param("maxExperience") BigDecimal maxExperience,
            Pageable pageable
    );

    List<Candidate> findByActiveTrueAndConsentToContactTrue();

    long countByActiveTrue();
}
