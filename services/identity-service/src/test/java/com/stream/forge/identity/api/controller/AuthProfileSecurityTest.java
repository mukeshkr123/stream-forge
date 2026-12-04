package com.stream.forge.identity.api.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.stream.forge.identity.application.usecase.RegisterAccountUseCase;
import com.stream.forge.identity.application.usecase.VerifyCredentialsUseCase;
import com.stream.forge.identity.infrastructure.security.SecurityConfiguration;

@WebMvcTest(AuthController.class)
@Import(SecurityConfiguration.class)
@ActiveProfiles({"test", "production"})
class AuthProfileSecurityTest {

  @Autowired
  private MockMvc mvc;

  @MockitoBean
  private RegisterAccountUseCase registerAccount;

  @MockitoBean
  private VerifyCredentialsUseCase verifyCredentials;

  @Test
  void deniesAuthenticationRoutesWhenAnAdditionalProfileIsActive() throws Exception {
    mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
  }
}
