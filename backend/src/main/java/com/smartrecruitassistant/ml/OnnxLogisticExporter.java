package com.smartrecruitassistant.ml;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Writes a small ONNX logistic-regression graph from trained coefficients.
 * The graph matches the packaged candidate_match.onnx contract:
 * input "features" [N, 8] and output "probabilities" [N, 2].
 */
public final class OnnxLogisticExporter {

    private OnnxLogisticExporter() {
    }

    public static byte[] export(double[] coefficients, double intercept) {
        byte[] graph = graph(coefficients, intercept);
        Proto model = new Proto();
        model.varintField(1, 8); // ir_version
        model.stringField(2, "smartrecruitassistant");
        model.bytesField(7, graph);
        Proto opset = new Proto();
        opset.stringField(1, "");
        opset.varintField(2, 13);
        model.bytesField(8, opset.bytes());
        return model.bytes();
    }

    private static byte[] graph(double[] coefficients, double intercept) {
        Proto graph = new Proto();
        graph.bytesField(1, node("logit", "Gemm", new String[] {"features", "weights", "bias"}, new String[] {"logit"}).bytes());
        graph.bytesField(1, node("positive", "Sigmoid", new String[] {"logit"}, new String[] {"p1"}).bytes());
        graph.bytesField(1, node("negative", "Sub", new String[] {"one", "p1"}, new String[] {"p0"}).bytes());
        Proto concatNode = new Proto();
        concatNode.stringField(1, "p0");
        concatNode.stringField(1, "p1");
        concatNode.stringField(2, "probabilities");
        concatNode.stringField(3, "probabilities");
        concatNode.stringField(4, "Concat");
        Proto axis = new Proto();
        axis.stringField(1, "axis");
        axis.varintField(3, 1);
        axis.varintField(20, 2);
        concatNode.bytesField(5, axis.bytes());
        graph.bytesField(1, concatNode.bytes());
        graph.stringField(2, "candidate_match");
        graph.bytesField(5, tensor("weights", new long[] {coefficients.length, 1}, toFloat(coefficients)));
        graph.bytesField(5, tensor("bias", new long[] {1}, new float[] {(float) intercept}));
        graph.bytesField(5, tensor("one", new long[] {1}, new float[] {1.0f}));
        graph.bytesField(11, valueInfo("features", new String[] {"batch", "8"}));
        graph.bytesField(12, valueInfo("probabilities", new String[] {"batch", "2"}));
        return graph.bytes();
    }

    private static Proto node(String name, String op, String[] inputs, String[] outputs) {
        Proto node = new Proto();
        for (String input : inputs) {
            node.stringField(1, input);
        }
        for (String output : outputs) {
            node.stringField(2, output);
        }
        node.stringField(3, name);
        node.stringField(4, op);
        return node;
    }

    private static byte[] tensor(String name, long[] dims, float[] values) {
        Proto tensor = new Proto();
        for (long dim : dims) {
            tensor.varintField(1, dim);
        }
        tensor.varintField(2, 1); // FLOAT
        for (float value : values) {
            tensor.floatField(4, value);
        }
        tensor.stringField(8, name);
        return tensor.bytes();
    }

    private static byte[] valueInfo(String name, String[] dims) {
        Proto shape = new Proto();
        for (String dim : dims) {
            Proto dimension = new Proto();
            if (dim.chars().allMatch(Character::isDigit)) {
                dimension.varintField(1, Long.parseLong(dim));
            } else {
                dimension.stringField(2, dim);
            }
            shape.bytesField(1, dimension.bytes());
        }
        Proto tensorType = new Proto();
        tensorType.varintField(1, 1);
        tensorType.bytesField(2, shape.bytes());
        Proto type = new Proto();
        type.bytesField(1, tensorType.bytes());
        Proto info = new Proto();
        info.stringField(1, name);
        info.bytesField(2, type.bytes());
        return info.bytes();
    }

    private static float[] toFloat(double[] values) {
        float[] converted = new float[values.length];
        for (int i = 0; i < values.length; i++) {
            converted[i] = (float) values[i];
        }
        return converted;
    }

    private static final class Proto {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();

        void varintField(int field, long value) {
            key(field, 0);
            varint(value);
        }

        void stringField(int field, String value) {
            bytesField(field, value.getBytes(StandardCharsets.UTF_8));
        }

        void bytesField(int field, byte[] value) {
            key(field, 2);
            varint(value.length);
            out.writeBytes(value);
        }

        void floatField(int field, float value) {
            key(field, 5);
            int bits = Float.floatToIntBits(value);
            out.write(bits & 0xff);
            out.write((bits >> 8) & 0xff);
            out.write((bits >> 16) & 0xff);
            out.write((bits >> 24) & 0xff);
        }

        byte[] bytes() {
            return out.toByteArray();
        }

        private void key(int field, int wire) {
            varint(((long) field << 3) | wire);
        }

        private void varint(long value) {
            long current = value;
            while ((current & ~0x7FL) != 0) {
                out.write((int) ((current & 0x7F) | 0x80));
                current >>>= 7;
            }
            out.write((int) current);
        }
    }
}
