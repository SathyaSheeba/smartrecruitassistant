package com.smartrecruitassistant.service;

import com.smartrecruitassistant.dto.CandidateRequest;
import com.smartrecruitassistant.dto.CandidateResponse;
import com.smartrecruitassistant.dto.PageResponse;
import com.smartrecruitassistant.entity.Candidate;
import com.smartrecruitassistant.entity.Skill;
import com.smartrecruitassistant.exception.ApiException;
import com.smartrecruitassistant.matching.SkillNormalizer;
import com.smartrecruitassistant.repository.ApplicationRepository;
import com.smartrecruitassistant.repository.CandidateRepository;
import com.smartrecruitassistant.security.CurrentUserService;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CandidateService {

    private final CandidateRepository candidateRepository;
    private final ApplicationRepository applicationRepository;
    private final SkillService skillService;
    private final SkillNormalizer skillNormalizer;
    private final ActivityService activityService;
    private final CurrentUserService currentUserService;
    private final ModelRefreshPublisher modelRefreshPublisher;

    public CandidateService(
            CandidateRepository candidateRepository,
            ApplicationRepository applicationRepository,
            SkillService skillService,
            SkillNormalizer skillNormalizer,
            ActivityService activityService,
            CurrentUserService currentUserService,
            ModelRefreshPublisher modelRefreshPublisher
    ) {
        this.candidateRepository = candidateRepository;
        this.applicationRepository = applicationRepository;
        this.skillService = skillService;
        this.skillNormalizer = skillNormalizer;
        this.activityService = activityService;
        this.currentUserService = currentUserService;
        this.modelRefreshPublisher = modelRefreshPublisher;
    }

    @Transactional
    public CandidateResponse create(CandidateRequest request) {
        if (candidateRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ApiException(HttpStatus.CONFLICT, "A candidate with this email already exists");
        }
        Candidate candidate = new Candidate();
        apply(candidate, request);
        Candidate saved = candidateRepository.save(candidate);
        activityService.record(currentUserService.requireCurrentUser(), saved, null, "CANDIDATE_CREATED",
                "Created candidate " + saved.getFullName());
        modelRefreshPublisher.dataChanged("candidate-created");
        return toResponse(saved, true);
    }

    @Transactional
    public CandidateResponse update(Long id, CandidateRequest request) {
        Candidate candidate = requireActiveOrAny(id);
        candidateRepository.findByEmailIgnoreCase(request.email())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ApiException(HttpStatus.CONFLICT, "A candidate with this email already exists");
                });
        apply(candidate, request);
        Candidate saved = candidateRepository.save(candidate);
        modelRefreshPublisher.dataChanged("candidate-updated");
        return toResponse(saved, true);
    }

    @Transactional
    public void deactivate(Long id) {
        Candidate candidate = requireActiveOrAny(id);
        candidate.setActive(false);
        candidateRepository.save(candidate);
        activityService.record(currentUserService.requireCurrentUser(), candidate, null, "CANDIDATE_DEACTIVATED",
                "Deactivated candidate " + candidate.getFullName());
        modelRefreshPublisher.dataChanged("candidate-deactivated");
    }

    @Transactional(readOnly = true)
    public CandidateResponse get(Long id) {
        return toResponse(requireActiveOrAny(id), true);
    }

    @Transactional(readOnly = true)
    public PageResponse<CandidateResponse> search(
            String q, String skill, String location, String availability,
            BigDecimal minExperience, BigDecimal maxExperience,
            int page, int size, String sort
    ) {
        String sortField = sort == null || sort.isBlank() ? "fullName" : sort.split(",")[0];
        Sort.Direction direction = sort != null && sort.endsWith(",desc") ? Sort.Direction.DESC : Sort.Direction.ASC;
        Page<Candidate> result = candidateRepository.search(
                blankToNull(q),
                skill == null || skill.isBlank() ? null : skillNormalizer.normalize(skill),
                blankToNull(location),
                blankToNull(availability),
                minExperience,
                maxExperience,
                PageRequest.of(page, size, Sort.by(direction, sortField))
        );
        return new PageResponse<>(
                result.getContent().stream().map(candidate -> toResponse(candidate, false)).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    public Candidate requireActive(Long id) {
        Candidate candidate = requireActiveOrAny(id);
        if (!candidate.isActive()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Candidate not found");
        }
        return candidate;
    }

    public Candidate requireActiveOrAny(Long id) {
        return candidateRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Candidate not found"));
    }

    private void apply(Candidate candidate, CandidateRequest request) {
        candidate.setFullName(request.fullName().trim());
        candidate.setEmail(request.email().trim().toLowerCase());
        candidate.setPhone(request.phone());
        candidate.setLocation(request.location());
        candidate.setExperienceYears(request.experienceYears());
        candidate.setEducation(request.education());
        candidate.setAvailability(request.availability() == null ? "AVAILABLE" : request.availability());
        candidate.setConsentToContact(request.consentToContact() == null || request.consentToContact());
        candidate.setContactPreference(request.contactPreference() == null ? "EMAIL" : request.contactPreference());
        candidate.setSummary(request.summary());
        candidate.setSkills(skillService.resolveSkills(request.skills()));
        candidate.setActive(true);
    }

    public CandidateResponse toResponse(Candidate candidate, boolean includeHistory) {
        List<CandidateResponse.ApplicationHistoryItem> history = includeHistory
                ? applicationRepository.findByCandidateId(candidate.getId()).stream()
                .map(application -> new CandidateResponse.ApplicationHistoryItem(
                        application.getId(),
                        application.getJob().getId(),
                        application.getJob().getTitle(),
                        application.getStatus(),
                        application.getAppliedAt()
                ))
                .toList()
                : List.of();
        return new CandidateResponse(
                candidate.getId(),
                candidate.getFullName(),
                candidate.getEmail(),
                candidate.getPhone(),
                candidate.getLocation(),
                candidate.getExperienceYears(),
                candidate.getEducation(),
                candidate.getAvailability(),
                candidate.isConsentToContact(),
                candidate.getContactPreference(),
                candidate.getResumeFileName(),
                candidate.getSummary(),
                candidate.isActive(),
                candidate.getLastActivityAt(),
                candidate.getSkills().stream().map(Skill::getName).sorted().toList(),
                history
        );
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
