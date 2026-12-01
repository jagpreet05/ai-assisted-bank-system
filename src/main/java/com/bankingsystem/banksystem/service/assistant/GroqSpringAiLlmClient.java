package com.bankingsystem.banksystem.service.assistant;

import com.bankingsystem.banksystem.config.AiAssistantProperties;
import com.bankingsystem.banksystem.dto.ChatMessageDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Spring AI implementation connecting to Groq via its OpenAI-compatible REST API.
 *
 * <p>Never logs customer prompts, transaction payloads, or API credentials.
 * Automatically handles upstream timeouts, rate limits, and outages with safe fallbacks.
 */
@Component
public class GroqSpringAiLlmClient implements BankingAssistantLlmClient {

    private static final Logger log = LoggerFactory.getLogger(GroqSpringAiLlmClient.class);

    private final AiAssistantProperties properties;
    private volatile OpenAiChatModel chatModel;

    public GroqSpringAiLlmClient(AiAssistantProperties properties) {
        this.properties = properties;
        initializeChatModel();
    }

    private synchronized void initializeChatModel() {
        if (!properties.isConfigured()) {
            this.chatModel = null;
            return;
        }

        try {
            SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
            int timeoutMs = properties.getTimeoutSeconds() * 1000;
            requestFactory.setConnectTimeout(timeoutMs);
            requestFactory.setReadTimeout(timeoutMs);

            RestClient.Builder restClientBuilder = RestClient.builder()
                    .requestFactory(requestFactory);

            String baseUrl = properties.getBaseUrl();
            String completionsPath = properties.getCompletionsPath();
            if (completionsPath == null || completionsPath.isBlank()) {
                completionsPath = "/v1/chat/completions";
            }

            // Guard against duplicate "/v1" if baseUrl was configured with a trailing "/v1"
            if (baseUrl != null) {
                baseUrl = baseUrl.trim();
                if (baseUrl.endsWith("/")) {
                    baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
                }
                if (baseUrl.endsWith("/v1") && completionsPath.startsWith("/v1")) {
                    baseUrl = baseUrl.substring(0, baseUrl.length() - 3);
                }
            }

            OpenAiApi openAiApi = OpenAiApi.builder()
                    .baseUrl(baseUrl)
                    .apiKey(properties.getApiKey())
                    .completionsPath(completionsPath)
                    .restClientBuilder(restClientBuilder)
                    .build();

            OpenAiChatOptions defaultOptions = OpenAiChatOptions.builder()
                    .model(properties.getModel())
                    .temperature(properties.getTemperature())
                    .maxTokens(properties.getMaxTokens())
                    .build();

            this.chatModel = OpenAiChatModel.builder()
                    .openAiApi(openAiApi)
                    .defaultOptions(defaultOptions)
                    .build();

            log.info("Groq Spring AI client successfully initialized with model: {}", properties.getModel());
        } catch (Exception e) {
            log.warn("Failed to initialize Groq Spring AI client: {}. Fallback mode active.", e.getMessage());
            this.chatModel = null;
        }
    }

    @Override
    public boolean isConfigured() {
        return properties.isConfigured() && this.chatModel != null;
    }

    @Override
    public String getModelName() {
        return properties.getModel();
    }

    @Override
    public String generateReply(String systemPrompt, List<ChatMessageDto> history, String userMessage) {
        if (!isConfigured()) {
            return "The AI banking assistant is currently unavailable as the LLM provider is not configured. "
                 + "Please contact your bank administrator or set the GROQ_API_KEY environment variable.";
        }

        try {
            List<Message> messages = new ArrayList<>();
            messages.add(new SystemMessage(systemPrompt));

            if (history != null) {
                for (ChatMessageDto prev : history) {
                    if (prev.getContent() == null || prev.getContent().isBlank()) {
                        continue;
                    }
                    if ("assistant".equalsIgnoreCase(prev.getRole())) {
                        messages.add(new AssistantMessage(prev.getContent()));
                    } else if ("user".equalsIgnoreCase(prev.getRole())) {
                        messages.add(new UserMessage(prev.getContent()));
                    }
                }
            }

            messages.add(new UserMessage(userMessage));

            Prompt prompt = new Prompt(messages);
            ChatResponse response = this.chatModel.call(prompt);

            if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
                return "I apologize, but I could not formulate a response. Please check your account dashboard or try again.";
            }

            String content = response.getResult().getOutput().getText();
            return content != null ? content : "";
        } catch (Exception e) {
            // Log generic error without leaking sensitive user prompts or customer records
            log.warn("LLM invocation error: {}", e.getMessage());
            return "I apologize, but our banking assistant is currently experiencing connectivity issues with the AI service. "
                 + "Please try again in a few moments or use the banking dashboard for your tasks.";
        }
    }
}
