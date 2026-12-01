package com.stream.forge.identity.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.DriverManager;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import com.stream.forge.identity.application.usecase.CreateAccountUseCase;
import com.stream.forge.identity.domain.model.Account;
import com.stream.forge.identity.domain.valueobject.EmailAddress;
import com.stream.forge.identity.testing.PostgresTestConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers
@ActiveProfiles("test")
class DatabaseRolesTest {

  private static final String MIGRATOR = "identity_migrator";
  private static final String RUNTIME = "identity_app";
  private static final String MIGRATOR_PASSWORD = "migration-test-fixture";
  private static final String RUNTIME_PASSWORD = "runtime-test-fixture";

  @Container
  static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(PostgresTestConfiguration.IMAGE)
      .withDatabaseName("streamforge_identity")
      .withUsername("postgres")
      .withPassword("bootstrap-test-fixture")
      .withEnv("IDENTITY_MIGRATOR_PASSWORD", MIGRATOR_PASSWORD)
      .withEnv("IDENTITY_APP_PASSWORD", RUNTIME_PASSWORD)
      .withCopyFileToContainer(MountableFile.forClasspathResource("postgres-bootstrap/init.sql"),
          "/docker-entrypoint-initdb.d/10-identity.sql");

  @DynamicPropertySource
  static void configureDatabaseRoles(DynamicPropertyRegistry properties) {
    properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    properties.add("spring.datasource.username", () -> RUNTIME);
    properties.add("spring.datasource.password", () -> RUNTIME_PASSWORD);
    properties.add("spring.flyway.url", POSTGRES::getJdbcUrl);
    properties.add("spring.flyway.user", () -> MIGRATOR);
    properties.add("spring.flyway.password", () -> MIGRATOR_PASSWORD);
  }

  @Autowired
  private JdbcTemplate jdbc;

  @Autowired
  private CreateAccountUseCase createAccount;

  @Test
  void shouldRunMigrationsAsMigratorAndDenyDdlToRuntimeRole() throws SQLException {
    try (var connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), MIGRATOR, MIGRATOR_PASSWORD);
        var statement = connection.createStatement()) {
      try (var migrations = statement.executeQuery("""
          SELECT count(*) FROM identity.flyway_schema_history
          WHERE success AND installed_by = 'identity_migrator' AND version IN ('1', '2')
          """)) {
        migrations.next();
        assertEquals(2, migrations.getInt(1));
      }
      // Apply the post-migration privilege revocation from the local setup procedure.
      statement.execute("REVOKE ALL PRIVILEGES ON identity.flyway_schema_history FROM identity_app");
    }

    assertEquals(RUNTIME, jdbc.queryForObject("SELECT current_user", String.class));
    Account account = createAccount.execute(new EmailAddress("roles@example.test"), "encoded-test-credential");
    assertEquals(1, jdbc.update("DELETE FROM identity.accounts WHERE id = ?", account.getAccountId().value()));

    assertPermissionDenied("CREATE TABLE identity.runtime_table (id UUID)");
    assertPermissionDenied("ALTER TABLE identity.accounts ADD COLUMN runtime_column TEXT");
    assertPermissionDenied("ALTER SCHEMA identity RENAME TO runtime_schema");
    assertPermissionDenied("SELECT * FROM identity.flyway_schema_history");
  }

  private void assertPermissionDenied(String sql) {
    DataAccessException denied = assertThrows(DataAccessException.class, () -> jdbc.execute(sql));
    assertEquals("42501", assertInstanceOf(SQLException.class, denied.getMostSpecificCause()).getSQLState());
  }
}
