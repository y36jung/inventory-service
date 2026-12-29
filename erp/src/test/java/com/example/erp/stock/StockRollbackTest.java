package com.example.erp.stock;

import com.example.erp.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Makes saving history fail, to prove that nothing else is saved either. */
class StockRollbackTest extends IntegrationTest {

    @MockitoBean
    private StockHistoryRepository history;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void productIsNotSavedIfItsHistoryFails() {
        when(history.save(any())).thenThrow(new IllegalStateException("history failed"));
        int stockRowsBefore = countStockRows();

        api.post().uri("/v1/products")
                .header("X-User-Id", "staff-1")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sku", "ROLLBACK-1", "name", "Hammer"))
                .exchange()
                .expectStatus().isEqualTo(500);

        verify(history).save(any());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM products WHERE sku = 'ROLLBACK-1'", Integer.class))
                .isZero();
        assertThat(countStockRows()).isEqualTo(stockRowsBefore);
    }

    private int countStockRows() {
        return jdbc.queryForObject("SELECT count(*) FROM stock", Integer.class);
    }
}
