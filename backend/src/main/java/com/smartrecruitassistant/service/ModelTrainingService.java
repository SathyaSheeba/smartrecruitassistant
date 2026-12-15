package com.smartrecruitassistant.service;

import com.smartrecruitassistant.entity.Application;
import com.smartrecruitassistant.entity.MatchFeedback;
import com.smartrecruitassistant.ml.LogisticRegressionTrainer;
import com.smartrecruitassistant.ml.MatchFeatures;
import com.smartrecruitassistant.ml.OnnxMatchPredictor;
import com.smartrecruitassistant.ml.TrainedModel;
import com.smartrecruitassistant.ml.TrainingRow;
import com.smartrecruitassistant.repository.ApplicationRepository;
import com.smartrecruitassistant.repository.MatchFeedbackRepository;
import jakarta.annotation.PreDestroy;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.smartrecruitassistant.ml.RecruitmentDataChanged;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ModelTrainingService {

    private static final Logger log = LoggerFactory.getLogger(ModelTrainingService.class);
    private static final Set<String> POSITIVE = Set.of("SHORTLISTED", "INTERVIEW", "SELECTED");
    private static final Set<String> NEGATIVE = Set.of("REJECTED");

    private final LogisticRegressionTrainer trainer;
    private final OnnxMatchPredictor predictor;
    private final MatchFeedbackRepository matchFeedbackRepository;
    private final ApplicationRepository applicationRepository;
    private final MatchingService matchingService;
    private final TransactionTemplate transactionTemplate;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final AtomicReference<ScheduledFuture<?>> pending = new AtomicReference<>();
    private volatile String lastReason = "startup";
    private volatile String lastError;

    public ModelTrainingService(
            LogisticRegressionTrainer trainer,
            OnnxMatchPredictor predictor,
            MatchFeedbackRepository matchFeedbackRepository,
            ApplicationRepository applicationRepository,
            MatchingService matchingService,
            PlatformTransactionManager transactionManager
    ) {
        this.trainer = trainer;
        this.predictor = predictor;
        this.matchFeedbackRepository = matchFeedbackRepository;
        this.applicationRepository = applicationRepository;
        this.matchingService = matchingService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setReadOnly(true);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void trainOnStartup() {
        requestRetrain("startup");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDataChanged(RecruitmentDataChanged event) {
        requestRetrain(event.reason());
    }

    public void requestRetrain(String reason) {
        lastReason = reason;
        ScheduledFuture<?> previous = pending.getAndSet(scheduler.schedule(this::retrainNow, 800, TimeUnit.MILLISECONDS));
        if (previous != null) {
            previous.cancel(false);
        }
    }

    public synchronized TrainedModel retrainNow() {
        try {
            List<TrainingRow> rows = transactionTemplate.execute(status -> collectRows());
            TrainedModel model = trainer.train(rows);
            predictor.applyTrainedModel(model);
            lastError = null;
            log.info("Retrained matching model after {}", lastReason);
            return model;
        } catch (Exception ex) {
            lastError = ex.getMessage();
            log.warn("Matching model retrain skipped: {}", ex.getMessage());
            return predictor.getLastTraining();
        }
    }

    private List<TrainingRow> collectRows() {
        try {
            List<TrainingRow> rows = new ArrayList<>(loadSeedRows());
            for (MatchFeedback feedback : matchFeedbackRepository.findAll()) {
                rows.add(new TrainingRow(new double[] {
                        feedback.getSkillOverlap(),
                        feedback.getRequiredCoverage(),
                        feedback.getExperienceFit(),
                        feedback.getLocationMatch(),
                        feedback.getRecencyScore(),
                        feedback.getRejectionPressure(),
                        feedback.getInterviewHistory(),
                        feedback.getPriorSelected()
                }, feedback.getShortlisted()));
            }
            for (Application application : applicationRepository.findAll()) {
                if (!POSITIVE.contains(application.getStatus()) && !NEGATIVE.contains(application.getStatus())) {
                    continue;
                }
                MatchFeatures features = matchingService.featuresFor(application.getJob(), application.getCandidate());
                double[] values = new double[8];
                float[] raw = features.toArray();
                for (int i = 0; i < raw.length; i++) {
                    values[i] = raw[i];
                }
                rows.add(new TrainingRow(values, POSITIVE.contains(application.getStatus()) ? 1 : 0));
            }
            return rows;
        } catch (Exception ex) {
            throw new IllegalStateException(ex.getMessage(), ex);
        }
    }

    public String getLastReason() {
        return lastReason;
    }

    public String getLastError() {
        return lastError;
    }

    private List<TrainingRow> loadSeedRows() throws Exception {
        List<TrainingRow> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource("ml/training_examples.csv").getInputStream(), StandardCharsets.UTF_8))) {
            String line = reader.readLine();
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length < 9) {
                    continue;
                }
                double[] features = new double[8];
                for (int i = 0; i < 8; i++) {
                    features[i] = Double.parseDouble(parts[i]);
                }
                rows.add(new TrainingRow(features, Integer.parseInt(parts[8].trim())));
            }
        }
        return rows;
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
    }
}
