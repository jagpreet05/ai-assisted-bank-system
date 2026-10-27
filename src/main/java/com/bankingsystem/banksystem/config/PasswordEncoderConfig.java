package com.bankingsystem.banksystem.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Configuration providing password hashing capability.
 *
 * <p>Uses {@link BCryptPasswordEncoder} from {@code spring-security-crypto}.
 * BCrypt is a salted, adaptive hash function specifically designed for secure
 * password storage.
 */
@Configuration
public class PasswordEncoderConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
