package com.smartrecruitassistant.llm;

import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Local retrieval embedding model used by RAG.
 * Tokens are hashed into a fixed vector so similar hiring documents rank higher.
 */
@Component
public class HashedEmbeddingModel {

    private static final int DIMENSIONS = 256;

    public float[] embed(String text) {
        float[] vector = new float[DIMENSIONS];
        if (text == null || text.isBlank()) {
            return vector;
        }
        String[] tokens = text.toLowerCase(Locale.ROOT).split("[^a-z0-9+#.]+");
        for (String token : tokens) {
            if (token.length() < 2) {
                continue;
            }
            int hash = Math.floorMod(token.hashCode(), DIMENSIONS);
            vector[hash] += 1.0f;
            if (token.length() > 4) {
                int gram = Math.floorMod(token.substring(0, 4).hashCode(), DIMENSIONS);
                vector[gram] += 0.35f;
            }
        }
        normalize(vector);
        return vector;
    }

    public double cosine(float[] left, float[] right) {
        double dot = 0;
        double leftNorm = 0;
        double rightNorm = 0;
        for (int i = 0; i < left.length; i++) {
            dot += left[i] * right[i];
            leftNorm += left[i] * left[i];
            rightNorm += right[i] * right[i];
        }
        if (leftNorm == 0 || rightNorm == 0) {
            return 0;
        }
        return dot / (Math.sqrt(leftNorm) * Math.sqrt(rightNorm));
    }

    private void normalize(float[] vector) {
        double sum = 0;
        for (float value : vector) {
            sum += value * value;
        }
        if (sum == 0) {
            return;
        }
        float norm = (float) Math.sqrt(sum);
        for (int i = 0; i < vector.length; i++) {
            vector[i] = vector[i] / norm;
        }
    }
}
