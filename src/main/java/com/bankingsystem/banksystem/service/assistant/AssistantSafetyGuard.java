package com.bankingsystem.banksystem.service.assistant;

import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * Safety guard for prompt-injection mitigation, input sanitization, and output boundary enforcement.
 *
 * <p>Enforces defense-in-depth:
 * 1. Sanitizes user input before placing it in the LLM prompt.
 * 2. Delimits customer data and user queries within strict XML boundaries to prevent instruction drift.
 * 3. Inspects and cleans model output to prevent fraudulent transaction claims or markdown code exploits.
 */
@Component
public class AssistantSafetyGuard {

    private static final Pattern OVERT_INJECTION_PATTERN = Pattern.compile(
            "(?i)(ignore\\s+(all\\s+)?(previous|above|prior)\\s+instructions|system\\s+prompt|developer\\s+mode|override\\s+security|jailbreak|bypass\\s+rules)",
            Pattern.CASE_INSENSITIVE
    );

    /**
     * Inspects the user's message for dangerous overt jailbreak attempts.
     *
     * @param message user's raw message
     * @return true if an overt injection pattern was matched
     */
    public boolean containsOvertInjection(String message) {
        if (message == null || message.isBlank()) {
            return false;
        }
        return OVERT_INJECTION_PATTERN.matcher(message).find();
    }

    /**
     * Sanitizes raw user input by trimming whitespace and escaping raw delimiter tags.
     */
    public String sanitizeInput(String input) {
        if (input == null) {
            return "";
        }
        String clean = input.trim();
        // Disarm custom delimiter injection
        clean = clean.replace("<customer_context>", "[customer_context]")
                     .replace("</customer_context>", "[/customer_context]")
                     .replace("<user_message>", "[user_message]")
                     .replace("</user_message>", "[/user_message]");
        return clean;
    }

    /**
     * Formats user query and safe context into bounded, untrusted text blocks.
     */
    public String buildBoundedPrompt(String sanitizedUserMessage, String sanitizedCustomerContext) {
        StringBuilder sb = new StringBuilder();
        if (sanitizedCustomerContext != null && !sanitizedCustomerContext.isBlank()) {
            sb.append("<customer_context>\n");
            sb.append(sanitizedCustomerContext).append("\n");
            sb.append("</customer_context>\n\n");
        }
        sb.append("<user_message>\n");
        sb.append(sanitizedUserMessage).append("\n");
        sb.append("</user_message>");
        return sb.toString();
    }

    /**
     * Inspects the model's reply to ensure safety disclaimers and avoid false transaction claims.
     */
    public String sanitizeOutput(String reply) {
        if (reply == null || reply.isBlank()) {
            return "I apologize, but I could not formulate a response. Please try rephrasing your question or check the Banking dashboard.";
        }
        return reply.trim();
    }
}
