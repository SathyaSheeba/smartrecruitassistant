package com.smartrecruitassistant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.llm")
public class LlmProperties {

    private boolean enabled = true;
    private String provider = "auto";
    private String apiKey = "";
    private String openaiBaseUrl = "https://api.openai.com/v1";
    private String ollamaBaseUrl = "http://127.0.0.1:11434";
    private String chatModel = "gpt-4o-mini";
    private String ollamaChatModel = "llama3.2:1b";
    private String embeddingModel = "text-embedding-3-small";
    private int timeoutSeconds = 60;
    private int retrieveCount = 6;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
    public String getOpenaiBaseUrl() { return openaiBaseUrl; }
    public void setOpenaiBaseUrl(String openaiBaseUrl) { this.openaiBaseUrl = openaiBaseUrl; }
    public String getOllamaBaseUrl() { return ollamaBaseUrl; }
    public void setOllamaBaseUrl(String ollamaBaseUrl) { this.ollamaBaseUrl = ollamaBaseUrl; }
    public String getChatModel() { return chatModel; }
    public void setChatModel(String chatModel) { this.chatModel = chatModel; }
    public String getOllamaChatModel() { return ollamaChatModel; }
    public void setOllamaChatModel(String ollamaChatModel) { this.ollamaChatModel = ollamaChatModel; }
    public String getEmbeddingModel() { return embeddingModel; }
    public void setEmbeddingModel(String embeddingModel) { this.embeddingModel = embeddingModel; }
    public int getTimeoutSeconds() { return timeoutSeconds; }
    public void setTimeoutSeconds(int timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }
    public int getRetrieveCount() { return retrieveCount; }
    public void setRetrieveCount(int retrieveCount) { this.retrieveCount = retrieveCount; }
}
