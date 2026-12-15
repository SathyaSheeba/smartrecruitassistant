package com.smartrecruitassistant.service;

import com.smartrecruitassistant.dto.JobRequest;
import com.smartrecruitassistant.dto.JobResponse;
import com.smartrecruitassistant.dto.PageResponse;
import com.smartrecruitassistant.entity.JobOpening;
import com.smartrecruitassistant.entity.JobSkill;
import com.smartrecruitassistant.entity.Skill;
import com.smartrecruitassistant.exception.ApiException;
import com.smartrecruitassistant.repository.JobOpeningRepository;
import com.smartrecruitassistant.security.CurrentUserService;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobService {

    private final JobOpeningRepository jobOpeningRepository;
    private final SkillService skillService;
    private final CurrentUserService currentUserService;
    private final ActivityService activityService;
    private final ModelRefreshPublisher modelRefreshPublisher;

    public JobService(
            JobOpeningRepository jobOpeningRepository,
            SkillService skillService,
            CurrentUserService currentUserService,
            ActivityService activityService,
            ModelRefreshPublisher modelRefreshPublisher
    ) {
        this.jobOpeningRepository = jobOpeningRepository;
        this.skillService = skillService;
        this.currentUserService = currentUserService;
        this.activityService = activityService;
        this.modelRefreshPublisher = modelRefreshPublisher;
    }

    @Transactional
    public JobResponse create(JobRequest request) {
        JobOpening job = new JobOpening();
        apply(job, request);
        job.setCreatedBy(currentUserService.requireCurrentUser());
        job.setStatus("OPEN");
        JobOpening saved = jobOpeningRepository.save(job);
        activityService.record(currentUserService.requireCurrentUser(), null, null, "JOB_CREATED",
                "Created job " + saved.getTitle());
        modelRefreshPublisher.dataChanged("job-created");
        return toResponse(saved);
    }

    @Transactional
    public JobResponse update(Long id, JobRequest request) {
        JobOpening job = require(id);
        job.getJobSkills().clear();
        apply(job, request);
        JobOpening saved = jobOpeningRepository.save(job);
        modelRefreshPublisher.dataChanged("job-updated");
        return toResponse(saved);
    }

    @Transactional
    public JobResponse changeStatus(Long id, String status) {
        JobOpening job = require(id);
        job.setStatus(status);
        JobOpening saved = jobOpeningRepository.save(job);
        modelRefreshPublisher.dataChanged("job-status-" + status);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public JobResponse get(Long id) {
        return toResponse(require(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<JobResponse> list(String status, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<JobOpening> result = status == null || status.isBlank()
                ? jobOpeningRepository.findAll(pageable)
                : jobOpeningRepository.findByStatus(status, pageable);
        return new PageResponse<>(
                result.getContent().stream().map(this::toResponse).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    public JobOpening require(Long id) {
        return jobOpeningRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Job not found"));
    }

    private void apply(JobOpening job, JobRequest request) {
        job.setTitle(request.title().trim());
        job.setDescription(request.description().trim());
        job.setLocation(request.location());
        job.setEmploymentType(request.employmentType());
        job.setMinExperience(request.minExperience());
        job.setMaxExperience(request.maxExperience());
        job.setSalaryMin(request.salaryMin());
        job.setSalaryMax(request.salaryMax());
        for (Skill skill : skillService.resolveSkills(request.requiredSkills())) {
            JobSkill jobSkill = new JobSkill();
            jobSkill.setSkill(skill);
            jobSkill.setRequired(true);
            job.addSkill(jobSkill);
        }
        if (request.preferredSkills() != null) {
            for (Skill skill : skillService.resolveSkills(request.preferredSkills())) {
                boolean alreadyRequired = job.getJobSkills().stream()
                        .anyMatch(existing -> existing.getSkill().getNormalizedName().equals(skill.getNormalizedName()));
                if (!alreadyRequired) {
                    JobSkill jobSkill = new JobSkill();
                    jobSkill.setSkill(skill);
                    jobSkill.setRequired(false);
                    job.addSkill(jobSkill);
                }
            }
        }
    }

    public JobResponse toResponse(JobOpening job) {
        List<String> required = job.getJobSkills().stream()
                .filter(JobSkill::isRequired)
                .map(jobSkill -> jobSkill.getSkill().getName())
                .toList();
        List<String> preferred = job.getJobSkills().stream()
                .filter(jobSkill -> !jobSkill.isRequired())
                .map(jobSkill -> jobSkill.getSkill().getName())
                .toList();
        return new JobResponse(
                job.getId(), job.getTitle(), job.getDescription(), job.getLocation(), job.getEmploymentType(),
                job.getMinExperience(), job.getMaxExperience(), job.getSalaryMin(), job.getSalaryMax(),
                job.getStatus(), job.getCreatedAt(), required, preferred
        );
    }
}
