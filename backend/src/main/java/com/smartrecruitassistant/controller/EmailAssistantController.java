package com.smartrecruitassistant.controller;

import com.smartrecruitassistant.service.EmailAssistantService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/email-assistant")
public class EmailAssistantController {

    private final EmailAssistantService emailAssistantService;

    public EmailAssistantController(EmailAssistantService emailAssistantService) {
        this.emailAssistantService = emailAssistantService;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return emailAssistantService.status();
    }

    @GetMapping("/outbox")
    public List<Map<String, Object>> outbox(@RequestParam(required = false) Long jobId) {
        return emailAssistantService.outbox(jobId);
    }

    @GetMapping("/jobs/{jobId}/check")
    public Map<String, Object> check(@PathVariable Long jobId) {
        return emailAssistantService.checkScreeningQueue(jobId);
    }

    @PostMapping("/jobs/{jobId}/send-screening")
    public Map<String, Object> send(@PathVariable Long jobId) {
        return emailAssistantService.sendScreeningInvites(jobId);
    }

    @GetMapping("/applications/{applicationId}/preview")
    public Map<String, Object> preview(@PathVariable Long applicationId) {
        return emailAssistantService.preview(applicationId);
    }
}
