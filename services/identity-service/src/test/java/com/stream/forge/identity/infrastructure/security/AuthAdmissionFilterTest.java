package com.stream.forge.identity.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class AuthAdmissionFilterTest {

  @Test
  void rejectsRequestsAboveTheAttemptLimit() throws Exception {
    var filter = new AuthAdmissionFilter(1);
    var accepted = new MockHttpServletResponse();
    filter.doFilter(authRequest(), accepted, new MockFilterChain());
    assertEquals(200, accepted.getStatus());

    var rejected = new MockHttpServletResponse();
    filter.doFilter(authRequest(), rejected, new MockFilterChain());

    assertEquals(429, rejected.getStatus());
    assertEquals("60", rejected.getHeader(HttpHeaders.RETRY_AFTER));
    assertEquals("no-store", rejected.getHeader(HttpHeaders.CACHE_CONTROL));
    assertEquals("{\"code\":\"TOO_MANY_REQUESTS\"}", rejected.getContentAsString());
  }

  @Test
  void rejectsAThirdInFlightRequestAndReopensAdmissionAfterCompletion() throws Exception {
    var filter = new AuthAdmissionFilter(10);
    var busy = new MockHttpServletResponse();

    filter.doFilter(authRequest(), new MockHttpServletResponse(), (firstRequest, firstResponse) ->
        filter.doFilter(authRequest(), new MockHttpServletResponse(), (secondRequest, secondResponse) ->
            filter.doFilter(authRequest(), busy, new MockFilterChain())));

    assertEquals(429, busy.getStatus());
    assertEquals("1", busy.getHeader(HttpHeaders.RETRY_AFTER));
    assertEquals("{\"code\":\"SERVER_BUSY\"}", busy.getContentAsString());

    var accepted = new MockHttpServletResponse();
    filter.doFilter(authRequest(), accepted, new MockFilterChain());
    assertEquals(200, accepted.getStatus());
  }

  private static MockHttpServletRequest authRequest() {
    var request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
    request.setContent(new byte[] {'{', '}'});
    return request;
  }
}
