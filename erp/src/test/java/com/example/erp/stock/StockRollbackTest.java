package com.example.erp.stock;

import com.example.erp.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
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

        post("/v1/products", Map.of("sku", "ROLLBACK-1", "name", "Hammer"))
                .expectStatus().isEqualTo(500);

        verify(history).save(any());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM products WHERE sku = 'ROLLBACK-1'", Integer.class))
                .isZero();
        assertThat(countStockRows()).isEqualTo(stockRowsBefore);
    }

    @Test
    void receiptIsNotSavedIfItsHistoryFails() {
        post("/v1/products", Map.of("sku", "ROLLBACK-2", "name", "Hammer")).expectStatus().isCreated();
        long id = jdbc.queryForObject("SELECT product_id FROM products WHERE sku = 'ROLLBACK-2'", Long.class);
        when(history.save(any())).thenThrow(new IllegalStateException("history failed"));

        post("/v1/products/" + id + "/receipts", Map.of("quantity", 5, "requestKey", "rollback-2"))
                .expectStatus().isEqualTo(500);

        assertThat(jdbc.queryForMap("SELECT stock_count, version FROM stock WHERE product_id = ?", id))
                .containsEntry("stock_count", 0)
                .containsEntry("version", 0L);
    }

    @Test
    void correctionIsNotSavedIfItsHistoryFails() {
        post("/v1/products", Map.of("sku", "ROLLBACK-3", "name", "Hammer")).expectStatus().isCreated();
        long id = jdbc.queryForObject("SELECT product_id FROM products WHERE sku = 'ROLLBACK-3'", Long.class);
        when(history.save(any())).thenThrow(new IllegalStateException("history failed"));

        post("/v1/products/" + id + "/corrections", Map.of("newCount", 12, "reason", "Recounted", "version", 0))
                .expectStatus().isEqualTo(500);

        assertThat(jdbc.queryForMap("SELECT stock_count, version FROM stock WHERE product_id = ?", id))
                .containsEntry("stock_count", 0)
                .containsEntry("version", 0L);
    }

    @Test
    void orderIsNotSavedIfItFailsPartway() {
        List<Long> ids = List.of(createStockedProduct("ROLLBACK-4A"), createStockedProduct("ROLLBACK-4B"));
        // The first product is completely saved, then the second one fails.
        when(history.save(any())).thenReturn(null).thenThrow(new IllegalStateException("history failed"));
        clearInvocations(history);

        post("/v1/orders", Map.of("requestKey", "rollback-4", "order", List.of(
                Map.of("productId", ids.get(0), "quantity", 2), Map.of("productId", ids.get(1), "quantity", 1))))
                .expectStatus().isEqualTo(500);

        verify(history, times(2)).save(any());
        for (long id : ids) {
            assertThat(jdbc.queryForObject("SELECT stock_count FROM stock WHERE product_id = ?", Integer.class, id))
                    .isEqualTo(10);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM order_items WHERE product_id = ?", Integer.class, id))
                    .isZero();
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM orders WHERE request_key = 'rollback-4'", Integer.class))
                .isZero();
    }

    private long createStockedProduct(String sku) {
        post("/v1/products", Map.of("sku", sku, "name", "Hammer")).expectStatus().isCreated();
        long id = jdbc.queryForObject("SELECT product_id FROM products WHERE sku = ?", Long.class, sku);
        jdbc.update("UPDATE stock SET stock_count = 10 WHERE product_id = ?", id);
        return id;
    }

    private RestTestClient.ResponseSpec post(String path, Map<String, Object> body) {
        return api.post().uri(path)
                .header("X-User-Id", "staff-1")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange();
    }

    private int countStockRows() {
        return jdbc.queryForObject("SELECT count(*) FROM stock", Integer.class);
    }
}
