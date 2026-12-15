package com.smartrecruitassistant.controller;

import com.smartrecruitassistant.dto.JobRequest;
import com.smartrecruitassistant.dto.JobResponse;
import com.smartrecruitassistant.dto.MatchResponse;
import com.smartrecruitassistant.dto.PageResponse;
import com.smartrecruitassistant.service.JobService;
import com.smartrecruitassistant.service.MatchingService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/jobs")
public class JobController {

    private final JobService jobService;
    private final MatchingService matchingService;

    public JobController(JobService jobService, MatchingService matchingService) {
        this.jobService = jobService;
        this.matchingService = matchingService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JobResponse create(@Valid @RequestBody JobRequest request) {
        return jobService.create(request);
    }

    @GetMapping
    public PageResponse<JobResponse> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return jobService.list(status, page, size);
    }

    @GetMapping("/{id}")
    public JobResponse get(@PathVariable Long id) {
        return jobService.get(id);
    }

    @PutMapping("/{id}")
    public JobResponse update(@PathVariable Long id, @Valid @RequestBody JobRequest request) {
        return jobService.update(id, request);
    }

    @PostMapping("/{id}/close")
    public JobResponse close(@PathVariable Long id) {
        return jobService.changeStatus(id, "CLOSED");
    }

    @PostMapping("/{id}/open")
    public JobResponse open(@PathVariable Long id) {
        return jobService.changeStatus(id, "OPEN");
    }

    @GetMapping("/{jobId}/matches")
    public List<MatchResponse> matches(@PathVariable Long jobId) {
        return matchingService.matchJob(jobId, false);
    }

    @GetMapping("/{jobId}/rediscovery")
    public List<MatchResponse> rediscovery(@PathVariable Long jobId) {
        return matchingService.matchJob(jobId, true);
    }
}
