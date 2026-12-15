package com.smartrecruitassistant.ml;

public record MatchFeatures(
        double skillOverlap,
        double requiredCoverage,
        double experienceFit,
        double locationMatch,
        double recencyScore,
        double rejectionPressure,
        double interviewHistory,
        double priorSelected
) {
    public float[] toArray() {
        return new float[] {
                (float) skillOverlap,
                (float) requiredCoverage,
                (float) experienceFit,
                (float) locationMatch,
                (float) recencyScore,
                (float) rejectionPressure,
                (float) interviewHistory,
                (float) priorSelected
        };
    }
}
