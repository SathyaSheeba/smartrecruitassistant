package com.smartrecruitassistant.ml;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LogisticRegressionTrainerTest {

    @Test
    void retrainsFromLabeledHiringExamples() {
        List<TrainingRow> rows = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            rows.add(new TrainingRow(new double[] {0.92, 0.94, 0.88, 1.0, 0.8, 0.05, 0.4, 0.0}, 1));
            rows.add(new TrainingRow(new double[] {0.12, 0.18, 0.2, 0.0, 0.1, 0.9, 0.0, 0.0}, 0));
        }
        TrainedModel model = new LogisticRegressionTrainer().train(rows);
        assertTrue(model.rows() == 80);
        assertTrue(model.f1() >= 0.8);
        double positive = sigmoid(model.intercept() + dot(model.coefficients(), rows.get(0).features()));
        double negative = sigmoid(model.intercept() + dot(model.coefficients(), rows.get(1).features()));
        assertTrue(positive > negative);
    }

    private double dot(double[] weights, double[] features) {
        double sum = 0;
        for (int i = 0; i < weights.length; i++) {
            sum += weights[i] * features[i];
        }
        return sum;
    }

    private double sigmoid(double value) {
        return 1.0 / (1.0 + Math.exp(-value));
    }
}
