package com.smartrecruitassistant.ml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import java.nio.FloatBuffer;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OnnxLogisticExporterTest {

    @Test
    void exportedOnnxMatchesCoefficientProbability() throws Exception {
        double[] coefficients = {
                3.572404384613037, 5.372020721435547, 2.3381803035736084, 1.989527702331543,
                1.189782977104187, -1.5731528997421265, 1.3881255388259888, 1.1254255771636963
        };
        double intercept = -8.151079177856445;
        float[] features = {0.9f, 0.95f, 0.9f, 1.0f, 0.8f, 0.1f, 0.4f, 0.0f};
        byte[] onnx = OnnxLogisticExporter.export(coefficients, intercept);

        OrtEnvironment environment = OrtEnvironment.getEnvironment();
        try (OrtSession session = environment.createSession(onnx, new OrtSession.SessionOptions());
             OnnxTensor tensor = OnnxTensor.createTensor(environment, FloatBuffer.wrap(features), new long[] {1, features.length});
             OrtSession.Result result = session.run(Map.of("features", tensor))) {
            float[][] probabilities = (float[][]) result.get("probabilities").orElseThrow().getValue();
            double logit = intercept;
            for (int i = 0; i < features.length; i++) {
                logit += coefficients[i] * features[i];
            }
            double expected = 1.0 / (1.0 + Math.exp(-logit));
            assertEquals(expected, probabilities[0][1], 0.0005);
            assertTrue(probabilities[0][1] > probabilities[0][0]);
        }
    }
}
