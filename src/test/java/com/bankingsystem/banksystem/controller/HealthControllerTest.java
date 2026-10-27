package com.bankingsystem.banksystem.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.bankingsystem.banksystem.security.CustomUserDetailsService;
import com.bankingsystem.banksystem.security.JwtService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(HealthController.class)
@AutoConfigureMockMvc(addFilters = false)
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    /**
     * Test 1 - HTTP status is 200 OK.
     *
     * @Test       marks this method as a JUnit 5 test.
     * @DisplayName gives a human-readable name in the test report.
     *
     * status().isOk() asserts the HTTP status code is 200.
     */
    @Test
    @DisplayName("GET /api/health returns HTTP 200 OK")
    void health_ReturnsHttpOk() throws Exception {
        mockMvc.perform(get("/api/health"))
               .andExpect(status().isOk());
    }

    /**
     * Test 2 - Content-Type is application/json.
     *
     * Spring auto-sets Content-Type to application/json because the controller
     * returns a Map and Jackson serialises it. This test verifies that behaviour.
     */
    @Test
    @DisplayName("GET /api/health returns Content-Type application/json")
    void health_ReturnsJsonContentType() throws Exception {
        mockMvc.perform(get("/api/health"))
               .andExpect(content().contentTypeCompatibleWith("application/json"));
    }

    /**
     * Test 3 - JSON body contains the correct fields and values.
     *
     * jsonPath("$.status") - evaluates a JSONPath expression against the response body.
     *   "$"       = the root JSON object
     *   ".status" = the "status" field
     * .value("UP") asserts the field equals "UP".
     */
    @Test
    @DisplayName("GET /api/health returns correct JSON body")
    void health_ReturnsCorrectBody() throws Exception {
        mockMvc.perform(get("/api/health"))
               .andExpect(jsonPath("$.status").value("UP"))
               .andExpect(jsonPath("$.application").value("Bank System"));
    }
}