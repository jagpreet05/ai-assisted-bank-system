package com.bankingsystem.banksystem.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * A single message entry in the conversation history.
 */
public class ChatMessageDto {

    @NotBlank(message = "Message role must not be blank")
    @Pattern(regexp = "^(?i)(user|assistant)$", message = "Role must be either 'user' or 'assistant'")
    private String role;

    @NotBlank(message = "Message content must not be blank")
    @Size(max = 1000, message = "History message content must not exceed 1000 characters")
    private String content;

    public ChatMessageDto() {
    }

    public ChatMessageDto(String role, String content) {
        this.role = role != null ? role.toLowerCase() : null;
        this.content = content;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role != null ? role.toLowerCase() : null;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
