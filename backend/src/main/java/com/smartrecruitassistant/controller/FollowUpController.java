package com.smartrecruitassistant.controller;

import com.smartrecruitassistant.dto.FollowUpRequest;
import com.smartrecruitassistant.dto.FollowUpResponse;
import com.smartrecruitassistant.service.FollowUpService;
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
@RequestMapping("/api/v1/follow-ups")
public class FollowUpController {

    private final FollowUpService followUpService;

    public FollowUpController(FollowUpService followUpService) {
        this.followUpService = followUpService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FollowUpResponse create(@Valid @RequestBody FollowUpRequest request) {
        return followUpService.create(request);
    }

    @GetMapping
    public List<FollowUpResponse> list(@RequestParam(required = false) String status) {
        return followUpService.list(status);
    }

    @PatchMapping("/{id}/complete")
    public FollowUpResponse complete(@PathVariable Long id) {
        return followUpService.complete(id);
    }
}
