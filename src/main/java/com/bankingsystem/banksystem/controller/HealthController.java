package com.bankingsystem.banksystem.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * HealthController - Exposes the GET /api/health endpoint.
 *
 * @RestController
 *   Combines @Controller + @ResponseBody.
 *   @Controller marks this class as a Spring MVC controller (Spring manages it).
 *   @ResponseBody tells Spring to write the method's return value directly into
 *   the HTTP response body as JSON (via Jackson), instead of looking for an HTML
 *   template file to render.
 *
 * @RequestMapping("/api")
 *   All endpoints in this class are prefixed with /api.
 *   A method annotated @GetMapping("/health") becomes GET /api/health.
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    /**
     * Handles GET /api/health
     *
     * @GetMapping("/health")
     *   A shortcut for @RequestMapping(method = RequestMethod.GET, path = "/health").
     *   Only HTTP GET requests to /api/health will be handled here.
     *
     * Return type Map<String, String>:
     *   Jackson serialises a Java Map to a JSON object automatically.
     *   LinkedHashMap preserves insertion order so the JSON fields appear
     *   in the order we add them: {"status":"UP","application":"Bank System"}.
     *
     * HTTP 200 OK is returned automatically when this method completes normally.
     */
    @GetMapping("/health")
    public Map<String, String> health() {
        Map<String, String> response = new LinkedHashMap<>();
        response.put("status", "UP");
        response.put("application", "Bank System");
        return response;
    }
}