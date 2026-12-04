package com.stream.forge.identity.infrastructure.security;

import java.io.IOException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class AuthAdmissionFilter extends OncePerRequestFilter {

  static final RequestMatcher AUTH_REQUESTS = new OrRequestMatcher(
      PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/auth/login"),
      PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/auth/register"));

  private static final int MAX_BODY_BYTES = 4096;

  private final Semaphore concurrentRequests = new Semaphore(2);
  private final int maxAttempts;
  private long windowStart = System.nanoTime();
  private int attempts;

  public AuthAdmissionFilter(int maxAttempts) {
    this.maxAttempts = maxAttempts;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !AUTH_REQUESTS.matches(request);
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    long length = request.getContentLengthLong();
    if (length < 0 || request.getHeader(HttpHeaders.TRANSFER_ENCODING) != null) {
      reject(response, HttpStatus.LENGTH_REQUIRED, "LENGTH_REQUIRED");
      return;
    }
    if (length > MAX_BODY_BYTES) {
      reject(response, HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE");
      return;
    }
    if (!allowAttempt()) {
      response.setHeader(HttpHeaders.RETRY_AFTER, "60");
      reject(response, HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS");
      return;
    }
    if (!concurrentRequests.tryAcquire()) {
      response.setHeader(HttpHeaders.RETRY_AFTER, "1");
      reject(response, HttpStatus.TOO_MANY_REQUESTS, "SERVER_BUSY");
      return;
    }

    try {
      chain.doFilter(request, response);
    } finally {
      concurrentRequests.release();
    }
  }

  private synchronized boolean allowAttempt() {
    long now = System.nanoTime();
    if (now - windowStart >= TimeUnit.MINUTES.toNanos(1)) {
      windowStart = now;
      attempts = 0;
    }
    if (attempts >= maxAttempts) {
      return false;
    }
    attempts++;
    return true;
  }

  private static void reject(HttpServletResponse response, HttpStatus status, String code) throws IOException {
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.getWriter().write("{\"code\":\"" + code + "\"}");
  }
}
