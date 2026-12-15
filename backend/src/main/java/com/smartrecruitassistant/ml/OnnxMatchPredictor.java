package com.smartrecruitassistant.ml;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.InputStream;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Loads the pretrained ONNX logistic regression model and predicts shortlist probability.
 * After retraining, a new ONNX graph is written and loaded so ranking stays on ONNX Runtime.
 */
@Component
public class OnnxMatchPredictor {

    private static final Logger log = LoggerFactory.getLogger(OnnxMatchPredictor.class);
    private static final Path RUNTIME_MODEL = Path.of("data", "runtime-candidate-match.onnx");

    private final ObjectMapper objectMapper;
    private OrtEnvironment environment;
    private OrtSession session;
    private double[] coefficients;
    private double intercept;
    private boolean onnxReady;
    private volatile boolean usingUpdatedModel;
    private volatile TrainedModel lastTraining;
    private volatile String modelName = "candidate_match.onnx";

    public OnnxMatchPredictor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void load() {
        loadCoefficients();
        try {
            environment = OrtEnvironment.getEnvironment();
            byte[] modelBytes;
            if (Files.exists(RUNTIME_MODEL)) {
                modelBytes = Files.readAllBytes(RUNTIME_MODEL);
                modelName = RUNTIME_MODEL.toString();
                usingUpdatedModel = true;
                log.info("Loaded retrained ONNX model from {}", RUNTIME_MODEL);
            } else {
                try (InputStream input = new ClassPathResource("models/candidate_match.onnx").getInputStream()) {
                    modelBytes = input.readAllBytes();
                }
                log.info("Loaded candidate matching ONNX model");
            }
            session = environment.createSession(modelBytes, new OrtSession.SessionOptions());
            onnxReady = true;
        } catch (Exception ex) {
            onnxReady = false;
            log.warn("ONNX Runtime could not load the model. Using coefficient fallback. {}", ex.getMessage());
        }
    }

    public double predict(MatchFeatures features) {
        if (onnxReady) {
            try {
                return predictWithOnnx(features.toArray());
            } catch (Exception ex) {
                log.warn("ONNX prediction failed, using coefficient fallback: {}", ex.getMessage());
            }
        }
        return predictWithCoefficients(features.toArray());
    }

    public boolean isOnnxReady() {
        return onnxReady;
    }

    public boolean isUsingUpdatedModel() {
        return usingUpdatedModel;
    }

    public String getModelName() {
        return modelName;
    }

    public TrainedModel getLastTraining() {
        return lastTraining;
    }

    public synchronized void applyTrainedModel(TrainedModel model) {
        this.coefficients = model.coefficients().clone();
        this.intercept = model.intercept();
        this.lastTraining = model;
        try {
            byte[] onnx = OnnxLogisticExporter.export(model.coefficients(), model.intercept());
            if (environment == null) {
                environment = OrtEnvironment.getEnvironment();
            }
            OrtSession next = environment.createSession(onnx, new OrtSession.SessionOptions());
            OrtSession previous = session;
            session = next;
            onnxReady = true;
            usingUpdatedModel = true;
            modelName = RUNTIME_MODEL.toString();
            Files.createDirectories(RUNTIME_MODEL.getParent());
            Files.write(RUNTIME_MODEL, onnx);
            if (previous != null) {
                previous.close();
            }
            log.info("Retrained ONNX model on {} rows. F1={}", model.rows(), model.f1());
        } catch (Exception ex) {
            usingUpdatedModel = true;
            log.warn("Retrained coefficients saved, but ONNX reload failed: {}", ex.getMessage());
        }
    }

    private double predictWithOnnx(float[] values) throws OrtException {
        try (OnnxTensor tensor = OnnxTensor.createTensor(environment, FloatBuffer.wrap(values), new long[] {1, values.length});
             OrtSession.Result result = session.run(Map.of("features", tensor))) {
            Object probabilities = result.get("probabilities").orElseThrow().getValue();
            if (probabilities instanceof float[][] matrix) {
                return matrix[0][1];
            }
            throw new IllegalStateException("Unexpected ONNX probability output");
        }
    }

    public double predictWithCoefficients(float[] values) {
        double logit = intercept;
        for (int i = 0; i < values.length; i++) {
            logit += coefficients[i] * values[i];
        }
        return 1.0 / (1.0 + Math.exp(-logit));
    }

    private void loadCoefficients() {
        try (InputStream input = new ClassPathResource("models/model_coefficients.json").getInputStream()) {
            JsonNode root = objectMapper.readTree(input);
            intercept = root.get("intercept").asDouble();
            coefficients = objectMapper.convertValue(root.get("coefficients"), double[].class);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to load matching model coefficients", ex);
        }
    }

    @PreDestroy
    public void close() throws OrtException {
        if (session != null) {
            session.close();
        }
    }
}
