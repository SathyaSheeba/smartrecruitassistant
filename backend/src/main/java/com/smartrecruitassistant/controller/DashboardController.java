package com.smartrecruitassistant.controller;

import com.smartrecruitassistant.dto.DashboardSummary;
import com.smartrecruitassistant.ml.OnnxMatchPredictor;
import com.smartrecruitassistant.repository.MatchFeedbackRepository;
import com.smartrecruitassistant.ml.TrainedModel;
import com.smartrecruitassistant.service.DashboardService;
import com.smartrecruitassistant.service.ModelTrainingService;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class DashboardController {

    private final DashboardService dashboardService;
    private final OnnxMatchPredictor onnxMatchPredictor;
    private final MatchFeedbackRepository matchFeedbackRepository;
    private final ModelTrainingService modelTrainingService;

    public DashboardController(
            DashboardService dashboardService,
            OnnxMatchPredictor onnxMatchPredictor,
            MatchFeedbackRepository matchFeedbackRepository,
            ModelTrainingService modelTrainingService
    ) {
        this.dashboardService = dashboardService;
        this.onnxMatchPredictor = onnxMatchPredictor;
        this.matchFeedbackRepository = matchFeedbackRepository;
        this.modelTrainingService = modelTrainingService;
    }

    @GetMapping("/dashboard/summary")
    public DashboardSummary summary() {
        return dashboardService.summary();
    }

    @GetMapping("/dashboard/insights")
    public Map<String, Object> insights() {
        return dashboardService.insights();
    }

    @GetMapping("/dashboard/analytics")
    public Map<String, Object> analytics() {
        return dashboardService.analytics();
    }

    @GetMapping("/ml/status")
    public Map<String, Object> mlStatus() {
        TrainedModel last = onnxMatchPredictor.getLastTraining();
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("onnxReady", onnxMatchPredictor.isOnnxReady());
        status.put("usingUpdatedModel", onnxMatchPredictor.isUsingUpdatedModel());
        status.put("model", onnxMatchPredictor.getModelName());
        status.put("algorithm", "ONNX logistic regression, retrained and reloaded whenever hiring data changes");
        status.put("feedbackRows", matchFeedbackRepository.count());
        status.put("positiveLabels", matchFeedbackRepository.countByShortlisted(1));
        status.put("negativeLabels", matchFeedbackRepository.countByShortlisted(0));
        status.put("lastRetrainReason", modelTrainingService.getLastReason());
        status.put("lastRetrainError", modelTrainingService.getLastError());
        if (last != null) {
            status.put("trainedAt", last.trainedAt().toString());
            status.put("trainingRows", last.rows());
            status.put("precision", last.precision());
            status.put("recall", last.recall());
            status.put("f1", last.f1());
        }
        status.put("note", "The model ranks candidates for human review. It never changes hiring status automatically.");
        return status;
    }
}
