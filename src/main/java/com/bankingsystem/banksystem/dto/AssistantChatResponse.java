package com.bankingsystem.banksystem.dto;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Outbound response payload from the AI banking assistant chat endpoint.
 *
 * <p>Never exposes system prompts, upstream tokens/keys, stack traces,
 * or raw provider error payloads to callers.
 */
public class AssistantChatResponse {

    private String reply;
    private String model;
    private String disclaimer;
    private List<String> suggestedActions = new ArrayList<>();
    private Instant timestamp;

    public static final String DEFAULT_DISCLAIMER =
            "This assistant provides general banking information and financial education only. "
            + "It does not provide binding financial, investment, legal, or tax advice, and cannot execute transactions directly.";

    public AssistantChatResponse() {
        this.timestamp = Instant.now();
        this.disclaimer = DEFAULT_DISCLAIMER;
    }

    public AssistantChatResponse(String reply, String model) {
        this.reply = reply;
        this.model = model;
        this.disclaimer = DEFAULT_DISCLAIMER;
        this.suggestedActions = new ArrayList<>();
        this.timestamp = Instant.now();
    }

    public AssistantChatResponse(String reply, String model, List<String> suggestedActions) {
        this.reply = reply;
        this.model = model;
        this.disclaimer = DEFAULT_DISCLAIMER;
        this.suggestedActions = suggestedActions != null ? suggestedActions : new ArrayList<>();
        this.timestamp = Instant.now();
    }

    public String getReply() {
        return reply;
    }

    public void setReply(String reply) {
        this.reply = reply;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getDisclaimer() {
        return disclaimer;
    }

    public void setDisclaimer(String disclaimer) {
        this.disclaimer = disclaimer;
    }

    public List<String> getSuggestedActions() {
        return suggestedActions;
    }

    public void setSuggestedActions(List<String> suggestedActions) {
        this.suggestedActions = suggestedActions != null ? suggestedActions : new ArrayList<>();
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }
}
