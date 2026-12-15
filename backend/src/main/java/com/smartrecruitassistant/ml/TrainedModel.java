package com.smartrecruitassistant.ml;

import java.time.Instant;

public record TrainedModel(
        double[] coefficients,
        double intercept,
        int rows,
        double precision,
        double recall,
        double f1,
        Instant trainedAt
) {
}
