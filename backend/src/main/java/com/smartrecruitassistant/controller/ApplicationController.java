package com.smartrecruitassistant.controller;

import com.smartrecruitassistant.dto.ApplicationRequest;
import com.smartrecruitassistant.dto.ApplicationResponse;
import com.smartrecruitassistant.dto.InterviewRequest;
import com.smartrecruitassistant.dto.InterviewResponse;
import com.smartrecruitassistant.dto.StatusUpdateRequest;
import com.smartrecruitassistant.service.ApplicationService;
import com.smartrecruitassistant.service.InterviewService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/applications")
public class ApplicationController {

    private final ApplicationService applicationService;
    private final InterviewService interviewService;

    public ApplicationController(ApplicationService applicationService, InterviewService interviewService) {
        this.applicationService = applicationService;
        this.interviewService = interviewService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationResponse create(@Valid @RequestBody ApplicationRequest request) {
        return applicationService.create(request);
    }

    @GetMapping
    public List<ApplicationResponse> list(@RequestParam(required = false) String status) {
        return applicationService.list(status);
    }

    @GetMapping("/{id}")
    public ApplicationResponse get(@PathVariable Long id) {
        return applicationService.get(id);
    }

    @PatchMapping("/{id}/status")
    public ApplicationResponse updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
        return applicationService.updateStatus(id, request);
    }

    @PostMapping("/{id}/interviews")
    @ResponseStatus(HttpStatus.CREATED)
    public InterviewResponse schedule(@PathVariable Long id, @Valid @RequestBody InterviewRequest request) {
        return interviewService.schedule(id, request);
    }
}
