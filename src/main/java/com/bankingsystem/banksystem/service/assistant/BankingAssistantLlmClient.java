package com.bankingsystem.banksystem.service.assistant;

import com.bankingsystem.banksystem.dto.ChatMessageDto;

import java.util.List;

/**
 * Contract for interacting with the hosted LLM provider.
 *
 * <p>Decouples higher-level banking assistant services from the underlying provider
 * (Groq, Spring AI, or mock implementations in test suites).
 */
public interface BankingAssistantLlmClient {

    /**
     * Checks if the LLM provider has valid configuration and API credentials.
     */
    boolean isConfigured();

    /**
     * Generates an assistant reply using the model.
     *
     * @param systemPrompt base system instructions and persona
     * @param history prior conversation messages
     * @param userMessage bounded user message containing optional sanitized context
     * @return generated assistant response text
     */
    String generateReply(String systemPrompt, List<ChatMessageDto> history, String userMessage);

    /**
     * Returns the model identifier.
     */
    String getModelName();
}
