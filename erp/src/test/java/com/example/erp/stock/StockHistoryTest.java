package com.example.erp.stock;

import com.example.erp.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.List;
import java.util.Map;

class StockHistoryTest extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    /** The warehouse lead's question: who changed this count, when and why? */
    @Test
    void showsWhoChangedStockAndWhyNewestFirst() {
        long id = createProduct("HISTORY-1");
        long otherId = createProduct("HISTORY-OTHER");
        receive(id, 10, "history-1", "sam");
        receive(otherId, 99, "history-other", "sam");
        post("/v1/products/" + id + "/corrections", "alex",
                Map.of("newCount", 8, "reason", "Two were broken", "version", 1));

        seeHistory(id, "").expectStatus().isOk()
                .expectBody()
                .jsonPath("$.entries.length()").isEqualTo(3)
                .jsonPath("$.entries[0].movementType").isEqualTo("CORRECTED")
                .jsonPath("$.entries[0].quantityChange").isEqualTo(-2)
                .jsonPath("$.entries[0].resultingCount").isEqualTo(8)
                .jsonPath("$.entries[0].reason").isEqualTo("Two were broken")
                .jsonPath("$.entries[0].changedBy").isEqualTo("alex")
                .jsonPath("$.entries[0].createdAt").exists()
                .jsonPath("$.entries[0].historyId").isNumber()
                .jsonPath("$.entries[1].movementType").isEqualTo("RECEIVED")
                .jsonPath("$.entries[1].changedBy").isEqualTo("sam")
                .jsonPath("$.entries[2].movementType").isEqualTo("PRODUCT_CREATED")
                .jsonPath("$.page").isEqualTo(0)
                .jsonPath("$.size").isEqualTo(50)
                .jsonPath("$.hasMore").isEqualTo(false);
    }

    @Test
    void splitsHistoryIntoPages() {
        long id = createProduct("HISTORY-PAGES");
        receive(id, 1, "history-pages-1", "sam");
        receive(id, 1, "history-pages-2", "sam");

        // Newest first, the resulting counts are 2, 1, 0.
        expectPage(id, "?page=0&size=2", List.of(2, 1), true);
        expectPage(id, "?page=1&size=2", List.of(0), false);
        expectPage(id, "?page=2&size=2", List.of(), false);
        expectPage(id, "?size=3", List.of(2, 1, 0), false);
    }

    @Test
    void rejectsInvalidPages() {
        long id = createProduct("HISTORY-INVALID");

        expectError(seeHistory(id, "?page=-1"), 400, "INVALID_REQUEST", "page");
        expectError(seeHistory(id, "?size=0"), 400, "INVALID_REQUEST", "size");
        expectError(seeHistory(id, "?size=101"), 400, "INVALID_REQUEST", "size");
        expectError(seeHistory(id, "?page=abc"), 400, "INVALID_REQUEST", null);
        seeHistory(id, "?size=100").expectStatus().isOk();
    }

    @Test
    void unknownProductIsNotFound() {
        expectError(seeHistory(999_999, ""), 404, "PRODUCT_NOT_FOUND", null);
    }

    private void expectPage(long id, String query, List<Integer> counts, boolean hasMore) {
        var body = seeHistory(id, query).expectStatus().isOk().expectBody()
                .jsonPath("$.entries.length()").isEqualTo(counts.size())
                .jsonPath("$.hasMore").isEqualTo(hasMore);
        for (int i = 0; i < counts.size(); i++) {
            body.jsonPath("$.entries[" + i + "].resultingCount").isEqualTo(counts.get(i));
        }
    }

    private RestTestClient.ResponseSpec seeHistory(long id, String query) {
        return api.get().uri("/v1/products/" + id + "/stock-history" + query).exchange();
    }

    private long createProduct(String sku) {
        post("/v1/products", "staff-1", Map.of("sku", sku, "name", "Hammer"));
        return jdbc.queryForObject("SELECT product_id FROM products WHERE sku = ?", Long.class, sku);
    }

    private void receive(long id, int quantity, String requestKey, String userId) {
        post("/v1/products/" + id + "/receipts", userId, Map.of("quantity", quantity, "requestKey", requestKey));
    }

    private void post(String path, String userId, Map<String, Object> body) {
        api.post().uri(path).header("X-User-Id", userId).contentType(MediaType.APPLICATION_JSON).body(body)
                .exchange().expectStatus().is2xxSuccessful();
    }
}
