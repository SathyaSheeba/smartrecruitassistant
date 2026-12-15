package com.smartrecruitassistant.llm;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HashedEmbeddingModelTest {

    @Test
    void similarHiringTextScoresHigherThanUnrelatedText() {
        HashedEmbeddingModel model = new HashedEmbeddingModel();
        float[] query = model.embed("Java Spring Boot backend engineer");
        float[] match = model.embed("Priya Shah Java Spring Boot SQL backend developer");
        float[] other = model.embed("Figma UI designer remote visual design");
        assertTrue(model.cosine(query, match) > model.cosine(query, other));
    }
}
