package com.stream.forge.identity.infrastructure.security;

import java.io.IOException;
import java.util.Arrays;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.context.NullSecurityContextRepository;

import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableWebSecurity
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SecurityConfiguration {

  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http, Environment environment,
      @Value("${identity.auth.max-attempts-per-minute:60}") int maxAttempts) throws Exception {
    String[] profiles = environment.getActiveProfiles();
    boolean localOnly = profiles.length > 0
        && Arrays.stream(profiles).allMatch(profile -> profile.equals("local") || profile.equals("test"));

    http.formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .requestCache(AbstractHttpConfigurer::disable)
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .securityContext(context -> context.securityContextRepository(new NullSecurityContextRepository()))
        .authorizeHttpRequests(auth -> {
          if (localOnly) {
            auth.requestMatchers(AuthAdmissionFilter.AUTH_REQUESTS).permitAll();
          }
          auth.requestMatchers(HttpMethod.GET, "/actuator/health").permitAll();
          auth.anyRequest().denyAll();
        })
        .exceptionHandling(exceptions -> exceptions
            .authenticationEntryPoint((request, response, exception) -> writeAccessDenied(response))
            .accessDeniedHandler((request, response, exception) -> writeAccessDenied(response)));

    if (localOnly) {
      http.csrf(AbstractHttpConfigurer::disable)
          .addFilterAfter(new AuthAdmissionFilter(maxAttempts), AuthorizationFilter.class);
    }

    return http.build();
  }

  private static void writeAccessDenied(HttpServletResponse response) throws IOException {
    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.getWriter().write("{\"code\":\"ACCESS_DENIED\"}");
  }
}
