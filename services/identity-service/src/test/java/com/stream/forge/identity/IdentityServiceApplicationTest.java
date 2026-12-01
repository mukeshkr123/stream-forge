package com.stream.forge.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.ConfigurableApplicationContext;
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

  @Test
  void shouldStartWithHealthyPostgres() throws Exception {
    mvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.components.db.status").value("UP"));
  }

  @Test
  void shouldApplyFlywayMigrationsAndValidateHibernateMappings() {
    assertEquals(List.of("1", "2"), jdbc.queryForList("""
        SELECT version FROM identity.flyway_schema_history
        WHERE success AND version IS NOT NULL ORDER BY installed_rank
        """, String.class));
    assertEquals("validate", entityManagerFactory.getProperties().get("hibernate.hbm2ddl.auto"));
    assertNotNull(entityManagerFactory.getMetamodel().entity(AccountJpaEntity.class));
    assertNotNull(entityManagerFactory.getMetamodel().entity(ProfileJpaEntity.class));
  }

  @Test
  void shouldRestartWithoutReapplyingMigrations() {
    List<Map<String, Object>> historyBeforeRestart;
    try (ConfigurableApplicationContext application = startApplication()) {
      historyBeforeRestart = readMigrationHistory(application.getBean(JdbcTemplate.class));
      assertEquals(2, historyBeforeRestart.size());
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
        SELECT installed_rank, version, checksum, installed_on, success
        FROM identity.flyway_schema_history WHERE version IS NOT NULL ORDER BY installed_rank
        """);
  }
}
