package com.example.erp;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabaseAccessTest extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void serviceConnectsAsUserApp() {
        assertThat(jdbc.queryForObject("SELECT current_user", String.class)).isEqualTo("user_app");
    }

    @Test
    void serviceCannotChangeHistory() {
        assertThatThrownBy(() -> jdbc.update("UPDATE stock_history SET reason = 'edited'"))
                .hasMessageContaining("permission denied");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM stock_history"))
                .hasMessageContaining("permission denied");
    }
}
