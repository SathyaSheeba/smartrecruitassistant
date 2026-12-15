package com.smartrecruitassistant.controller;

import com.smartrecruitassistant.service.InitialScreenAgentService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/initial-screen")
public class InitialScreenAgentController {

    private final InitialScreenAgentService initialScreenAgentService;

    public InitialScreenAgentController(InitialScreenAgentService initialScreenAgentService) {
        this.initialScreenAgentService = initialScreenAgentService;
    }

    @GetMapping("/jobs/{jobId}/candidates")
    public List<Map<String, Object>> candidates(@PathVariable Long jobId) {
        return initialScreenAgentService.candidatesForJob(jobId);
    }

    @PostMapping("/sessions")
    public Map<String, Object> start(@RequestBody Map<String, Object> request) {
        return initialScreenAgentService.start(longValue(request.get("jobId")), longValue(request.get("candidateId")));
    }

    @GetMapping("/sessions/{id}")
    public Map<String, Object> get(@PathVariable Long id) {
        return initialScreenAgentService.get(id);
    }

    @PostMapping("/sessions/{id}/answers")
    public Map<String, Object> answer(@PathVariable Long id, @RequestBody Map<String, Object> request) {
        int index = request.get("questionIndex") instanceof Number number ? number.intValue() : Integer.parseInt(String.valueOf(request.get("questionIndex")));
        return initialScreenAgentService.answer(id, index, String.valueOf(request.getOrDefault("answer", "")));
    }

    @PostMapping("/sessions/{id}/evaluate")
    public Map<String, Object> evaluate(@PathVariable Long id) {
        return initialScreenAgentService.evaluate(id);
    }

    @GetMapping("/candidates/{candidateId}")
    public List<Map<String, Object>> candidateSessions(@PathVariable Long candidateId) {
        return initialScreenAgentService.forCandidate(candidateId);
    }

    private Long longValue(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.valueOf(String.valueOf(value));
    }
}
