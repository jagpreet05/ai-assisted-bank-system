package com.bankingsystem.banksystem.controller;

import com.bankingsystem.banksystem.config.PasswordEncoderConfig;
import com.bankingsystem.banksystem.config.SecurityConfig;
import com.bankingsystem.banksystem.dto.AssistantChatResponse;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.exception.RateLimitExceededException;
import com.bankingsystem.banksystem.security.CustomUserDetailsService;
import com.bankingsystem.banksystem.security.JwtAccessDeniedHandler;
import com.bankingsystem.banksystem.security.JwtAuthenticationEntryPoint;
import com.bankingsystem.banksystem.security.JwtAuthenticationFilter;
import com.bankingsystem.banksystem.security.JwtService;
import com.bankingsystem.banksystem.security.UserPrincipal;
import com.bankingsystem.banksystem.service.assistant.BankingAssistantService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BankingAssistantController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class, PasswordEncoderConfig.class})
class BankingAssistantControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BankingAssistantService assistantService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    private final UserPrincipal customerPrincipal = new UserPrincipal(
            1L, "alice@example.com", "hash", Customer.Role.CUSTOMER, Customer.OnboardingStatus.APPROVED
    );

    @Test
    @DisplayName("POST /api/assistant/chat without auth → 401 Unauthorized")
    void chat_NoAuth_Returns401() throws Exception {
        mockMvc.perform(post("/api/assistant/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Hello\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/assistant/chat with valid auth → 200 OK with assistant response")
    void chat_WithAuth_Returns200() throws Exception {
        AssistantChatResponse response = new AssistantChatResponse(
                "You can initiate a transfer in the app.",
                "llama-3.3-70b-versatile",
                List.of("Go to Transfers", "View Transaction Ledger")
        );
        when(assistantService.processChat(any(), any())).thenReturn(response);

        mockMvc.perform(post("/api/assistant/chat")
                        .with(user(customerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"How do I transfer money?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("You can initiate a transfer in the app."))
                .andExpect(jsonPath("$.model").value("llama-3.3-70b-versatile"))
                .andExpect(jsonPath("$.disclaimer").isNotEmpty())
                .andExpect(jsonPath("$.suggestedActions[0]").value("Go to Transfers"));
    }

    @Test
    @DisplayName("POST /api/assistant/chat with blank message → 400 Bad Request")
    void chat_BlankMessage_Returns400() throws Exception {
        mockMvc.perform(post("/api/assistant/chat")
                        .with(user(customerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors.message").value("Message must not be blank"));
    }

    @Test
    @DisplayName("POST /api/assistant/chat with message > 1000 characters → 400 Bad Request")
    void chat_OversizedMessage_Returns400() throws Exception {
        String longMessage = "a".repeat(1001);
        mockMvc.perform(post("/api/assistant/chat")
                        .with(user(customerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"" + longMessage + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors.message").value("Message must not exceed 1000 characters"));
    }

    @Test
    @DisplayName("POST /api/assistant/chat with invalid history role → 400 Bad Request")
    void chat_InvalidHistoryRole_Returns400() throws Exception {
        String payload = "{\"message\":\"Hello\",\"history\":[{\"role\":\"hacker\",\"content\":\"test\"}]}";
        mockMvc.perform(post("/api/assistant/chat")
                        .with(user(customerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("POST /api/assistant/chat when rate limit exceeded → 429 Too Many Requests")
    void chat_RateLimitExceeded_Returns429() throws Exception {
        when(assistantService.processChat(any(), any()))
                .thenThrow(new RateLimitExceededException("Rate limit exceeded: You have sent too many requests."));

        mockMvc.perform(post("/api/assistant/chat")
                        .with(user(customerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Hello\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.message").value("Rate limit exceeded: You have sent too many requests."));
    }
}
