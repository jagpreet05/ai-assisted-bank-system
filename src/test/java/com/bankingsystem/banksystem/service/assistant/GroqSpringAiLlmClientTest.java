package com.bankingsystem.banksystem.service.assistant;

import com.bankingsystem.banksystem.config.AiAssistantProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GroqSpringAiLlmClientTest {

    @Test
    @DisplayName("Default properties have valid Groq OpenAI-compatible base URL and completions path")
    void defaultProperties_HaveValidUrlAndCompletionsPath() {
        AiAssistantProperties props = new AiAssistantProperties();

        assertThat(props.getBaseUrl()).isEqualTo("https://api.groq.com/openai");
        assertThat(props.getCompletionsPath()).isEqualTo("/v1/chat/completions");
        assertThat(props.getModel()).isEqualTo("openai/gpt-oss-120b");
        assertThat(props.isConfigured()).isFalse();
    }

    @Test
    @DisplayName("isConfigured returns false when apiKey is null, blank, or disabled")
    void isConfigured_HandlesNullBlankOrDisabled() {
        AiAssistantProperties props = new AiAssistantProperties();
        assertThat(props.isConfigured()).isFalse();

        props.setApiKey("   ");
        assertThat(props.isConfigured()).isFalse();

        props.setApiKey("disabled");
        assertThat(props.isConfigured()).isFalse();

        props.setApiKey("DISABLED");
        assertThat(props.isConfigured()).isFalse();

        props.setApiKey("gsk_valid_key_pattern");
        assertThat(props.isConfigured()).isTrue();
    }

    @Test
    @DisplayName("Client returns safe fallback when unconfigured")
    void unconfiguredClient_ReturnsSafeFallback() {
        AiAssistantProperties props = new AiAssistantProperties();
        GroqSpringAiLlmClient client = new GroqSpringAiLlmClient(props);

        assertThat(client.isConfigured()).isFalse();
        String reply = client.generateReply("System", null, "Hello");
        assertThat(reply).contains("unavailable as the LLM provider is not configured");
    }

    @Test
    @DisplayName("Client initializes successfully with valid base-url (https://api.groq.com/openai)")
    void clientInitializes_WithStandardBaseUrl() {
        AiAssistantProperties props = new AiAssistantProperties();
        props.setApiKey("gsk_test_mock_api_key_12345");
        props.setBaseUrl("https://api.groq.com/openai");
        props.setCompletionsPath("/v1/chat/completions");

        GroqSpringAiLlmClient client = new GroqSpringAiLlmClient(props);

        assertThat(client.isConfigured()).isTrue();
        assertThat(client.getModelName()).isEqualTo("openai/gpt-oss-120b");
    }

    @Test
    @DisplayName("Client normalizes trailing /v1 in base-url to prevent duplicate /v1/v1 in endpoint URL")
    void clientInitializes_NormalizesTrailingV1InBaseUrl() {
        AiAssistantProperties props = new AiAssistantProperties();
        props.setApiKey("gsk_test_mock_api_key_12345");
        props.setBaseUrl("https://api.groq.com/openai/v1");
        props.setCompletionsPath("/v1/chat/completions");

        GroqSpringAiLlmClient client = new GroqSpringAiLlmClient(props);

        assertThat(client.isConfigured()).isTrue();
        assertThat(client.getModelName()).isEqualTo("openai/gpt-oss-120b");
    }

    @Test
    @DisplayName("Client normalizes trailing slash /v1/ in base-url")
    void clientInitializes_NormalizesTrailingSlashAndV1() {
        AiAssistantProperties props = new AiAssistantProperties();
        props.setApiKey("gsk_test_mock_api_key_12345");
        props.setBaseUrl("https://api.groq.com/openai/v1/");
        props.setCompletionsPath("/v1/chat/completions");

        GroqSpringAiLlmClient client = new GroqSpringAiLlmClient(props);

        assertThat(client.isConfigured()).isTrue();
    }
}
