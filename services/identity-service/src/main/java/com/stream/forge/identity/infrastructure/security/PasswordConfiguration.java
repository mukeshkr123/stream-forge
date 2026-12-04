package com.stream.forge.identity.infrastructure.security;

import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class PasswordConfiguration {

  @Bean
  public PasswordEncoder passwordEncoder() {
    PasswordEncoder argon2 = new Argon2PasswordEncoder(
        16,        // Salt length in bytes
        32,        // Hash length in bytes
        1,         // Parallelism
        19 * 1024, // Memory in KiB
        2          // Iterations
    );

    return new DelegatingPasswordEncoder("argon2id", Map.of("argon2id", argon2));
  }
}
