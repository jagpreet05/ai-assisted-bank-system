package com.bankingsystem.banksystem.controller;

import com.bankingsystem.banksystem.dto.AssistantChatRequest;
import com.bankingsystem.banksystem.dto.AssistantChatResponse;
import com.bankingsystem.banksystem.security.UserPrincipal;
import com.bankingsystem.banksystem.service.assistant.BankingAssistantService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for the AI Banking Assistant.
 *
 * <p>All chat interactions require valid customer JWT authentication.
 * The customer identity is derived strictly from the authenticated principal.
 */
@RestController
@RequestMapping("/api/assistant")
public class BankingAssistantController {

    private final BankingAssistantService assistantService;

    public BankingAssistantController(BankingAssistantService assistantService) {
        this.assistantService = assistantService;
    }

    /**
     * Handles conversation turns with the AI Banking Assistant.
     *
     * @param request validated chat request payload
     * @param principal authenticated JWT user principal
     * @return assistant reply and safe metadata
     */
    @PostMapping("/chat")
    public ResponseEntity<AssistantChatResponse> chat(
            @Valid @RequestBody AssistantChatRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Full authentication is required to access the AI Banking Assistant.");
        }
        AssistantChatResponse response = assistantService.processChat(principal, request);
        return ResponseEntity.ok(response);
    }
}
