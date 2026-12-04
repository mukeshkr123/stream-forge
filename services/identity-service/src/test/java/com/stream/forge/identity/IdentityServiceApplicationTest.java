package com.stream.forge.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.stream.forge.identity.infrastructure.persistence.entity.AccountJpaEntity;
import com.stream.forge.identity.infrastructure.persistence.entity.ProfileJpaEntity;
import com.stream.forge.identity.testing.PostgresTestConfiguration;

import jakarta.persistence.EntityManagerFactory;

@SpringBootTest(properties = "management.endpoint.health.show-details=always")
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class IdentityServiceApplicationTest {

  @Container
  @ServiceConnection
  static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(PostgresTestConfiguration.IMAGE);

  @Autowired
  private MockMvc mvc;

  @Autowired
  private JdbcTemplate jdbc;

  @Autowired
  private EntityManagerFactory entityManagerFactory;

  @Autowired
  private Flyway flyway;

  @Test
  void shouldStartWithHealthyPostgres() throws Exception {
    mvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.components.db.status").value("UP"));
  }

  @Test
  void shouldRegisterAndVerifyCredentialsWithoutCreatingASession() throws Exception {
    String email = UUID.randomUUID() + "@example.test";
    String credentials = """
        {"email":"%s","password":"a sample registration password"}
        """.formatted(email);
    try {
      for (int attempt = 0; attempt < 2; attempt++) {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(credentials))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
            .andExpect(jsonPath("$.message").value("Registration request processed."));
      }

      mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(credentials))
          .andExpect(status().isNoContent())
          .andExpect(content().string(""))
          .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
          .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    } finally {
      jdbc.update("DELETE FROM identity.accounts WHERE canonical_email = ?", email);
    }
  }

  @Test
  void shouldReturnGenericValidationAndCredentialErrors() throws Exception {
    for (String invalid : List.of(
        "{\"email\":\"user@example.test\",\"password\":\"short\"}",
        "{\"email\":\"user@example.test\",\"password\":\"a sample registration password\",\"extra\":true}",
        "{\"email\":\" \"}", "{")) {
      mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(invalid))
          .andExpect(status().isBadRequest())
          .andExpect(content().json("""
              {"code":"VALIDATION_ERROR","message":"Invalid request"}
              """));
    }

    mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
        .content("{\"email\":\"unknown@example.test\",\"password\":\"wrong password\"}"))
        .andExpect(status().isForbidden())
        .andExpect(content().json("""
            {"code":"INVALID_CREDENTIALS","message":"Invalid credentials"}
            """));
  }

  @Test
  void shouldRejectChunkedAndOversizedAuthenticationRequests() throws Exception {
    mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}")
        .header(HttpHeaders.TRANSFER_ENCODING, "chunked"))
        .andExpect(status().isLengthRequired())
        .andExpect(jsonPath("$.code").value("LENGTH_REQUIRED"));

    mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(" ".repeat(4097)))
        .andExpect(status().isPayloadTooLarge())
        .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"));
  }

  @Test
  void shouldApplyFlywayMigrationsAndValidateHibernateMappings() {
    List<String> versions = jdbc.queryForList("""
        SELECT version FROM identity.flyway_schema_history
        WHERE success AND version IS NOT NULL ORDER BY installed_rank
        """, String.class);
    assertTrue(versions.containsAll(List.of("1", "2")));
    assertEquals(0, flyway.info().pending().length);
    assertEquals("validate", entityManagerFactory.getProperties().get("hibernate.hbm2ddl.auto"));
    assertNotNull(entityManagerFactory.getMetamodel().entity(AccountJpaEntity.class));
    assertNotNull(entityManagerFactory.getMetamodel().entity(ProfileJpaEntity.class));
  }

  @Test
  void shouldRestartWithoutReapplyingMigrations() {
    List<Map<String, Object>> historyBeforeRestart;
    try (ConfigurableApplicationContext application = startApplication()) {
      historyBeforeRestart = readMigrationHistory(application.getBean(JdbcTemplate.class));
      assertTrue(historyBeforeRestart.size() >= 2);
    }

    try (ConfigurableApplicationContext restarted = startApplication()) {
      assertEquals(historyBeforeRestart, readMigrationHistory(restarted.getBean(JdbcTemplate.class)));
    }
  }

  private static ConfigurableApplicationContext startApplication() {
    return new SpringApplicationBuilder(IdentityServiceApplication.class)
        .profiles("test")
        .web(WebApplicationType.NONE)
        .run("--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
            "--spring.datasource.username=" + POSTGRES.getUsername(),
            "--spring.datasource.password=" + POSTGRES.getPassword(),
            "--spring.flyway.url=" + POSTGRES.getJdbcUrl(),
            "--spring.flyway.user=" + POSTGRES.getUsername(),
            "--spring.flyway.password=" + POSTGRES.getPassword());
  }

  private static List<Map<String, Object>> readMigrationHistory(JdbcTemplate jdbc) {
    return jdbc.queryForList("""
        SELECT installed_rank, version, script, checksum, installed_on, success
        FROM identity.flyway_schema_history ORDER BY installed_rank
        """);
  }
}
