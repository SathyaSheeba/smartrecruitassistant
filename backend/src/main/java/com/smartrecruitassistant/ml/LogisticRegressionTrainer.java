package com.smartrecruitassistant.ml;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class LogisticRegressionTrainer {

    public TrainedModel train(List<TrainingRow> rows) {
        if (rows == null || rows.size() < 8) {
            throw new IllegalArgumentException("At least 8 labeled rows are required to retrain the matching model");
        }
        List<TrainingRow> shuffled = new ArrayList<>(rows);
        Collections.shuffle(shuffled);
        int split = Math.max(6, (int) Math.round(shuffled.size() * 0.75));
        List<TrainingRow> train = shuffled.subList(0, Math.min(split, shuffled.size() - 2));
        List<TrainingRow> test = shuffled.subList(train.size(), shuffled.size());

        int features = train.get(0).features().length;
        double[] weights = new double[features];
        double bias = 0;
        double learningRate = 0.15;

        for (int epoch = 0; epoch < 350; epoch++) {
            for (TrainingRow row : train) {
                double prediction = sigmoid(dot(weights, row.features()) + bias);
                double error = prediction - row.label();
                for (int i = 0; i < features; i++) {
                    weights[i] -= learningRate * error * row.features()[i];
                }
                bias -= learningRate * error;
            }
        }

        int truePositive = 0;
        int falsePositive = 0;
        int falseNegative = 0;
        for (TrainingRow row : test) {
            int predicted = sigmoid(dot(weights, row.features()) + bias) >= 0.5 ? 1 : 0;
            if (predicted == 1 && row.label() == 1) truePositive++;
            if (predicted == 1 && row.label() == 0) falsePositive++;
            if (predicted == 0 && row.label() == 1) falseNegative++;
        }
        double precision = truePositive + falsePositive == 0 ? 0 : truePositive / (double) (truePositive + falsePositive);
        double recall = truePositive + falseNegative == 0 ? 0 : truePositive / (double) (truePositive + falseNegative);
        double f1 = precision + recall == 0 ? 0 : 2 * precision * recall / (precision + recall);
        return new TrainedModel(weights, bias, rows.size(), round(precision), round(recall), round(f1), Instant.now());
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

    private double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
