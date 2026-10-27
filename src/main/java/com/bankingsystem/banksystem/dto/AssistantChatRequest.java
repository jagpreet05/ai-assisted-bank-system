package com.bankingsystem.banksystem.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.ArrayList;
import java.util.List;

/**
 * Inbound request payload for the AI banking assistant chat endpoint.
 */
public class AssistantChatRequest {

    @NotBlank(message = "Message must not be blank")
    @Size(max = 1000, message = "Message must not exceed 1000 characters")
    private String message;

    @Size(max = 6, message = "Conversation history cannot exceed 6 messages")
    @Valid
    private List<ChatMessageDto> history = new ArrayList<>();

    public AssistantChatRequest() {
    }

    public AssistantChatRequest(String message) {
        this.message = message;
        this.history = new ArrayList<>();
    }

    public AssistantChatRequest(String message, List<ChatMessageDto> history) {
        this.message = message;
        this.history = history != null ? history : new ArrayList<>();
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public List<ChatMessageDto> getHistory() {
        return history;
    }

    public void setHistory(List<ChatMessageDto> history) {
        this.history = history != null ? history : new ArrayList<>();
    }
}
