package com.smartrecruitassistant.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartrecruitassistant.config.LlmProperties;
import com.smartrecruitassistant.dto.AssistantAskRequest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LlmGateway {

    private static final Logger log = LoggerFactory.getLogger(LlmGateway.class);

    private final LlmProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public LlmGateway(LlmProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .build();
    }

    public Map<String, Object> status() {
        ResolvedProvider provider = resolve();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("enabled", properties.isEnabled());
        body.put("ready", provider.ready());
        body.put("provider", provider.name());
        body.put("chatModel", provider.chatModel());
        body.put("embeddingModel", "hashed-256");
        body.put("rag", true);
        body.put("message", provider.message());
        return body;
    }

    public boolean ready() {
        return properties.isEnabled() && resolve().ready();
    }

    public String chat(String systemPrompt, List<AssistantAskRequest.ChatTurn> history, String userPrompt) {
        ResolvedProvider provider = resolve();
        if (!provider.ready()) {
            throw new IllegalStateException(provider.message());
        }
        try {
            List<Map<String, String>> messages = new ArrayList<>();
            messages.add(Map.of("role", "system", "content", systemPrompt));
            if (history != null) {
                history.stream()
                        .filter(turn -> turn != null && turn.content() != null && !turn.content().isBlank())
                        .limit(12)
                        .forEach(turn -> messages.add(Map.of(
                                "role", "assistant".equalsIgnoreCase(turn.role()) ? "assistant" : "user",
                                "content", turn.content()
                        )));
            }
            messages.add(Map.of("role", "user", "content", userPrompt));

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", provider.chatModel());
            payload.put("messages", messages);
            payload.put("temperature", 0.2);
            payload.put("max_tokens", 180);
            payload.put("stream", false);
            payload.put("keep_alive", "30m");

            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(provider.chatUrl()))
                    .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)));
            if (provider.apiKey() != null && !provider.apiKey().isBlank()) {
                builder.header("Authorization", "Bearer " + provider.apiKey());
            }
            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                throw new IllegalStateException("LLM request failed with status " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body());
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            if (content.isBlank()) {
                content = root.path("message").path("content").asText("");
            }
            if (content.isBlank()) {
                throw new IllegalStateException("LLM returned an empty answer");
            }
            return content.trim();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("LLM request was interrupted");
        } catch (Exception ex) {
            log.warn("LLM chat failed: {}", ex.getMessage());
            throw new IllegalStateException("LLM chat failed: " + ex.getMessage());
        }
    }

    private ResolvedProvider resolve() {
        if (!properties.isEnabled()) {
            return new ResolvedProvider("disabled", false, "", "", "", "LLM is disabled for this environment.");
        }
        String requested = properties.getProvider() == null ? "auto" : properties.getProvider().toLowerCase();
        boolean hasKey = properties.getApiKey() != null && !properties.getApiKey().isBlank();
        if (("openai".equals(requested) || "auto".equals(requested)) && hasKey) {
            return new ResolvedProvider(
                    "openai",
                    true,
                    properties.getChatModel(),
                    trimSlash(properties.getOpenaiBaseUrl()) + "/chat/completions",
                    properties.getApiKey(),
                    "OpenAI chat model is configured."
            );
        }
        if ("openai".equals(requested) && !hasKey) {
            return new ResolvedProvider("openai", false, properties.getChatModel(), "", "", "OPENAI_API_KEY is not set.");
        }
        String ollamaModel = ollamaModel();
        if (ollamaModel != null) {
            return new ResolvedProvider(
                    "ollama",
                    true,
                    ollamaModel,
                    trimSlash(properties.getOllamaBaseUrl()) + "/v1/chat/completions",
                    "ollama",
                    "Local Ollama LLM is ready."
            );
        }
        return new ResolvedProvider(
                "none",
                false,
                properties.getOllamaChatModel(),
                "",
                "",
                "No LLM is ready. Start Ollama with model " + properties.getOllamaChatModel() + " or set OPENAI_API_KEY."
        );
    }

    private String ollamaModel() {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(trimSlash(properties.getOllamaBaseUrl()) + "/api/tags"))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                return null;
            }
            JsonNode models = objectMapper.readTree(response.body()).path("models");
            if (!models.isArray() || models.isEmpty()) {
                return null;
            }
            String wanted = properties.getOllamaChatModel();
            String first = null;
            for (JsonNode model : models) {
                String name = model.path("name").asText("");
                if (first == null && !name.isBlank()) {
                    first = name;
                }
                if (name.equals(wanted) || name.startsWith(wanted)) {
                    return name;
                }
            }
            return first;
        } catch (Exception ex) {
            return null;
        }
    }

    private String trimSlash(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    private record ResolvedProvider(
            String name,
            boolean ready,
            String chatModel,
            String chatUrl,
            String apiKey,
            String message
    ) {
    }
}
