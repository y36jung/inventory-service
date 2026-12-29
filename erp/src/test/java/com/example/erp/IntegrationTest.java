package com.example.erp;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Map;

/**
 * Base for tests that call the real API over HTTP. All test classes share one temporary PostgreSQL
 * container, built with the real migrations. The service connects as user_app, as in production.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class IntegrationTest {

    private static final String APP_PASSWORD = "test-app-password";

    private static final PostgreSQLContainer DATABASE =
            new PostgreSQLContainer("postgres:17").withUsername("admin");

    static {
        DATABASE.start();
        Flyway.configure()
                .dataSource(DATABASE.getJdbcUrl(), DATABASE.getUsername(), DATABASE.getPassword())
                .locations("filesystem:db/migration")
                .placeholders(Map.of("user_app_password", APP_PASSWORD))
                .load()
                .migrate();
    }

    @LocalServerPort
    private int port;

    protected RestTestClient api;

    @DynamicPropertySource
    static void databaseSettings(DynamicPropertyRegistry registry) {
        registry.add("DB_URL", DATABASE::getJdbcUrl);
        registry.add("DB_USERNAME", () -> "user_app");
        registry.add("DB_PASSWORD", () -> APP_PASSWORD);
    }

    @BeforeEach
    void createClient() {
        api = RestTestClient.bindToServer().baseUrl(url("")).build();
    }

    protected String url(String path) {
        return "http://localhost:" + port + path;
    }

    /** Pass null for field when no single field is at fault. */
    protected static void expectError(RestTestClient.ResponseSpec response, int status, String code, String field) {
        var body = response.expectStatus().isEqualTo(status).expectBody().jsonPath("$.code").isEqualTo(code);
        if (field == null) {
            body.jsonPath("$.field").doesNotExist();
        } else {
            body.jsonPath("$.field").isEqualTo(field);
        }
    }
}
