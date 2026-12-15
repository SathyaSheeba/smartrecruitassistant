package com.smartrecruitassistant.controller;

import com.smartrecruitassistant.dto.CandidateInsightResponse;
import com.smartrecruitassistant.dto.CandidateJourneyResponse;
import com.smartrecruitassistant.dto.CandidateRequest;
import com.smartrecruitassistant.dto.CandidateResponse;
import com.smartrecruitassistant.dto.PageResponse;
import com.smartrecruitassistant.dto.ResumePreviewResponse;
import com.smartrecruitassistant.service.CandidateService;
import com.smartrecruitassistant.service.ResumeService;
import com.smartrecruitassistant.service.ScreeningService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/candidates")
public class CandidateController {

    private final CandidateService candidateService;
    private final ResumeService resumeService;
    private final ScreeningService screeningService;

    public CandidateController(CandidateService candidateService, ResumeService resumeService, ScreeningService screeningService) {
        this.candidateService = candidateService;
        this.resumeService = resumeService;
        this.screeningService = screeningService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CandidateResponse create(@Valid @RequestBody CandidateRequest request) {
        return candidateService.create(request);
    }

    @GetMapping
    public PageResponse<CandidateResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String skill,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String availability,
            @RequestParam(required = false) BigDecimal minExperience,
            @RequestParam(required = false) BigDecimal maxExperience,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "fullName") String sort
    ) {
        return candidateService.search(q, skill, location, availability, minExperience, maxExperience, page, size, sort);
    }

    @GetMapping("/search")
    public PageResponse<CandidateResponse> searchAlias(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String skill,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String availability,
            @RequestParam(required = false) BigDecimal minExperience,
            @RequestParam(required = false) BigDecimal maxExperience,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "fullName") String sort
    ) {
        return candidateService.search(q, skill, location, availability, minExperience, maxExperience, page, size, sort);
    }

    @GetMapping("/{id:\\d+}")
    public CandidateResponse get(@PathVariable Long id) {
        return candidateService.get(id);
    }

    @GetMapping("/{id:\\d+}/journey")
    public CandidateJourneyResponse journey(@PathVariable Long id) {
        return screeningService.journey(id);
    }

    @GetMapping("/{id:\\d+}/insight")
    public CandidateInsightResponse insight(@PathVariable Long id) {
        return screeningService.insight(id);
    }

    @PutMapping("/{id:\\d+}")
    public CandidateResponse update(@PathVariable Long id, @Valid @RequestBody CandidateRequest request) {
        return candidateService.update(id, request);
    }

    @DeleteMapping("/{id:\\d+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable Long id) {
        candidateService.deactivate(id);
    }

    @PostMapping("/{id:\\d+}/resume")
    public ResumePreviewResponse uploadResume(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return resumeService.upload(id, file);
    }
}
