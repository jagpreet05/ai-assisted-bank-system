package com.bankingsystem.banksystem.controller;

import com.bankingsystem.banksystem.dto.AuthResponse;
import com.bankingsystem.banksystem.dto.LoginRequest;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.exception.CustomerNotEligibleForLoginException;
import com.bankingsystem.banksystem.exception.InvalidCredentialsException;
import com.bankingsystem.banksystem.security.CustomUserDetailsService;
import com.bankingsystem.banksystem.security.JwtService;
import com.bankingsystem.banksystem.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    @Test
    @DisplayName("POST /api/auth/login returns 200 OK with JWT token on valid credentials")
    void login_Returns200WithJwtToken() throws Exception {
        LoginRequest request = new LoginRequest("user@example.com", "Password123!");
        AuthResponse response = new AuthResponse(
                "mock.jwt.token",
                3600000L,
                1L,
                "user@example.com",
                Customer.Role.CUSTOMER,
                Customer.OnboardingStatus.APPROVED
        );

        when(authService.login(any(LoginRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("mock.jwt.token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.email").value("user@example.com"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/auth/login returns 401 Unauthorized on invalid credentials")
    void login_Returns401OnInvalidCredentials() throws Exception {
        LoginRequest request = new LoginRequest("user@example.com", "WrongPassword!");

        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new InvalidCredentialsException("Invalid email or password."));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid email or password."));
    }

    @Test
    @DisplayName("POST /api/auth/login returns 401 Unauthorized for PENDING customer")
    void login_Returns401ForPendingCustomer() throws Exception {
        LoginRequest request = new LoginRequest("pending@example.com", "Password123!");

        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new CustomerNotEligibleForLoginException("Login rejected: customer account onboarding is pending approval."));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Login rejected: customer account onboarding is pending approval."));
    }

    @Test
    @DisplayName("POST /api/auth/login returns 400 Bad Request on blank credentials")
    void login_Returns400OnBlankCredentials() throws Exception {
        LoginRequest request = new LoginRequest("", "");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.password").exists());
    }
}
