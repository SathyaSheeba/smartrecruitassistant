package com.smartrecruitassistant.controller;

import com.smartrecruitassistant.dto.InterviewFeedbackRequest;
import com.smartrecruitassistant.dto.InterviewRequest;
import com.smartrecruitassistant.dto.InterviewResponse;
import com.smartrecruitassistant.service.InterviewService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/interviews")
public class InterviewController {

    private final InterviewService interviewService;

    public InterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @GetMapping
    public List<InterviewResponse> list() {
        return interviewService.list();
    }

    @PutMapping("/{id}")
    public InterviewResponse reschedule(@PathVariable Long id, @Valid @RequestBody InterviewRequest request) {
        return interviewService.reschedule(id, request);
    }

    @PostMapping("/{id}/cancel")
    public InterviewResponse cancel(@PathVariable Long id) {
        return interviewService.cancel(id);
    }

    @PostMapping("/{id}/feedback")
    public InterviewResponse feedback(@PathVariable Long id, @Valid @RequestBody InterviewFeedbackRequest request) {
        return interviewService.feedback(id, request);
    }
}
