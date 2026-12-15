package com.smartrecruitassistant.controller;

import com.smartrecruitassistant.dto.AssistantAskRequest;
import com.smartrecruitassistant.service.AssistantService;
import com.smartrecruitassistant.service.ScreeningService;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/assistant")
public class AssistantController {

    private final AssistantService assistantService;
    private final ScreeningService screeningService;

    public AssistantController(AssistantService assistantService, ScreeningService screeningService) {
        this.assistantService = assistantService;
        this.screeningService = screeningService;
    }

    @PostMapping("/ask")
    public Map<String, Object> ask(@RequestBody AssistantAskRequest request) {
        return assistantService.ask(request);
    }

    @PostMapping("/upload")
    public Map<String, Object> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String question
    ) {
        return assistantService.upload(file, question);
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return assistantService.status();
    }

    @GetMapping("/suggestions")
    public Map<String, Object> suggestions(@RequestParam(required = false) Long jobId) {
        return assistantService.suggestions(jobId);
    }

    @PostMapping("/screen")
    public Map<String, Object> screen(
            @RequestParam String role,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String jdText,
            @RequestParam(required = false) MultipartFile jdFile
    ) {
        return screeningService.validateRole(role, location, jdText, jdFile);
    }

    @PostMapping("/screen/{jobId}/start")
    public Map<String, Object> startScreen(@PathVariable Long jobId) {
        return screeningService.startInitialScreen(jobId);
    }
}
