package com.bankingsystem.banksystem.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration properties for the AI Banking Assistant.
 *
 * <p>Binds to {@code groq.*} properties with safe defaults. Real API keys
 * should be supplied via the {@code GROQ_API_KEY} environment variable.
 */
@Configuration
@ConfigurationProperties(prefix = "groq")
public class AiAssistantProperties {

    /**
     * API key for the Groq OpenAI-compatible endpoint.
     */
    private String apiKey;

    /**
     * Base URL for the OpenAI-compatible API.
     * Default for Groq is "https://api.groq.com/openai" because Spring AI
     * appends the completions path ("/v1/chat/completions") to the base URL.
     */
    private String baseUrl = "https://api.groq.com/openai";

    /**
     * Completions endpoint path. Defaults to "/v1/chat/completions".
     */
    private String completionsPath = "/v1/chat/completions";

    /**
     * Hosted model identifier.
     * Production recommendation on Groq: openai/gpt-oss-120b
     */
    private String model = "openai/gpt-oss-120b";

    /**
     * Upstream HTTP request timeout in seconds.
     */
    private int timeoutSeconds = 30;

    /**
     * Maximum response generation tokens.
     */
    private int maxTokens = 1024;

    /**
     * Sampling temperature for reasoning balance.
     */
    private double temperature = 0.5;

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getCompletionsPath() {
        return completionsPath;
    }

    public void setCompletionsPath(String completionsPath) {
        this.completionsPath = completionsPath;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(int timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }

    public int getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(int maxTokens) {
        this.maxTokens = maxTokens;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank() && !"disabled".equalsIgnoreCase(apiKey.trim());
    }
}
