package com.smartrecruitassistant.ml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class OnnxMatchPredictorTest {

    @Test
    void modelLoadsAndPredictionsAreReproducible() throws Exception {
        OnnxMatchPredictor predictor = new OnnxMatchPredictor(new ObjectMapper());
        predictor.load();
        MatchFeatures features = new MatchFeatures(0.9, 0.95, 0.9, 1.0, 0.8, 0.1, 0.4, 0.0);
        double first = predictor.predict(features);
        double second = predictor.predict(features);
        double fallback = predictor.predictWithCoefficients(features.toArray());

        assertEquals(first, second, 0.0001);
        assertTrue(first > 0.5);
        assertEquals(first, fallback, 0.02);

        predictor.applyTrainedModel(new TrainedModel(
                new double[] {3.57, 5.37, 2.34, 1.99, 1.19, -1.57, 1.39, 1.13},
                -8.15,
                20,
                0.8,
                0.8,
                0.8,
                java.time.Instant.now()
        ));
        double retrained = predictor.predict(features);
        assertTrue(predictor.isOnnxReady());
        assertTrue(predictor.isUsingUpdatedModel());
        assertEquals(retrained, predictor.predictWithCoefficients(features.toArray()), 0.02);
        predictor.close();
    }
}
