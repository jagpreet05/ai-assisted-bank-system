package com.bankingsystem.banksystem.security;

import com.bankingsystem.banksystem.controller.HealthController;
import com.bankingsystem.banksystem.service.AccountService;
import com.bankingsystem.banksystem.service.AuthService;
import com.bankingsystem.banksystem.service.CustomerService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end security filter integration test verifying public vs protected endpoint rules,
 * unauthenticated rejection (401), and invalid token handling.
 */
@SpringBootTest(properties = {
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration"
})
@AutoConfigureMockMvc
class SecurityFilterTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private com.bankingsystem.banksystem.repository.CustomerRepository customerRepository;

    @MockitoBean
    private CustomerService customerService;

    @MockitoBean
    private AccountService accountService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private com.bankingsystem.banksystem.service.TransferService transferService;

    @MockitoBean
    private com.bankingsystem.banksystem.service.TransactionService transactionService;

    @MockitoBean
    private com.bankingsystem.banksystem.service.TransactionAnalyzerService transactionAnalyzerService;

    @MockitoBean
    private com.bankingsystem.banksystem.service.assistant.BankingAssistantService bankingAssistantService;

    @MockitoBean
    private com.bankingsystem.banksystem.service.assistant.AssistantContextService assistantContextService;

    @Test
    @DisplayName("POST /api/assistant/chat without token returns 401 Unauthorized")
    void postAssistantChat_WithoutToken_Returns401() throws Exception {
        mockMvc.perform(post("/api/assistant/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"What is my balance?\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("GET /api/health is public and returns 200 without token")
    void health_IsPublic_Returns200() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("POST /api/customers/register is public and does not require authentication")
    void register_IsPublic_DoesNotReturn401() throws Exception {
        mockMvc.perform(post("/api/customers/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Test\",\"email\":\"test@example.com\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest()); // reaches controller validation, not 401
    }

    @Test
    @DisplayName("POST /api/auth/login is public and does not require authentication")
    void login_IsPublic_DoesNotReturn401ForMissingToken() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest()); // reaches controller validation, not 401
    }

    @Test
    @DisplayName("GET /api/customers/me without token returns 401 Unauthorized")
    void getMe_WithoutToken_Returns401() throws Exception {
        mockMvc.perform(get("/api/customers/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Full authentication is required to access this resource. Please provide a valid Bearer token."));
    }

    @Test
    @DisplayName("GET /api/accounts/me without token returns 401 Unauthorized")
    void getAccounts_WithoutToken_Returns401() throws Exception {
        mockMvc.perform(get("/api/accounts/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("POST /api/transfers without token returns 401 Unauthorized")
    void postTransfers_WithoutToken_Returns401() throws Exception {
        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientAccountNumber\":\"100000000001\",\"amount\":100.00}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("GET /api/transactions/me without token returns 401 Unauthorized")
    void getTransactions_WithoutToken_Returns401() throws Exception {
        mockMvc.perform(get("/api/transactions/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("PATCH /api/customers/1/status without token returns 401 Unauthorized")
    void patchStatus_WithoutToken_Returns401() throws Exception {
        mockMvc.perform(patch("/api/customers/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("POST /api/accounts/1/deposit without token returns 401 Unauthorized")
    void postDeposit_WithoutToken_Returns401() throws Exception {
        mockMvc.perform(post("/api/accounts/1/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":100.00}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("Access with invalid/malformed Bearer token returns 401 Unauthorized")
    void access_WithInvalidToken_Returns401() throws Exception {
        mockMvc.perform(get("/api/customers/me")
                        .header("Authorization", "Bearer this-is-a-completely-invalid-jwt-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }
}
