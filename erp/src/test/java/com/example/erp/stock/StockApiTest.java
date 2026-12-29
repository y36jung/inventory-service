package com.example.erp.stock;

import com.example.erp.IntegrationTest;
import com.example.erp.RunTogether;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class StockApiTest extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void seesStockByIdAndBySku() {
        long id = createProduct("SEE-1");
        receive(id, 7, "see-1").expectStatus().isOk();

        for (String path : List.of("/v1/products/" + id + "/stock",
                "/v1/products/by-sku/SEE-1/stock", "/v1/products/by-sku/see-1/stock")) {
            api.get().uri(path).exchange().expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.productId").isEqualTo((int) id)
                    .jsonPath("$.stockCount").isEqualTo(7)
                    .jsonPath("$.version").isEqualTo(1)
                    .jsonPath("$.lastUpdated").exists();
        }
    }

    @Test
    void unknownProductsAreNotFound() {
        createProduct("STRASSE");

        expectError(api.get().uri("/v1/products/999999/stock").exchange(), 404, "PRODUCT_NOT_FOUND", null);
        expectError(receive(999_999, 5, "unknown-1"), 404, "PRODUCT_NOT_FOUND", null);
        // Includes labels that aren't SKUs. Turning ß into capitals gives SS, which must not match STRASSE.
        for (String scanned : List.of("NOPE", "PIPE-3/4", "https://supplier.com/item/42", "A B", "straße")) {
            URI uri = URI.create(url("/v1/products/by-sku/"
                    + URLEncoder.encode(scanned, StandardCharsets.UTF_8).replace("+", "%20") + "/stock"));
            expectError(api.get().uri(uri).exchange(), 404, "PRODUCT_NOT_FOUND", null);
        }
    }

    @Test
    void receivingAddsStockAndAHistoryEntry() {
        long id = createProduct("RECEIVE-1");

        receive(id, 10, "receive-1a").expectStatus().isOk()
                .expectBody().jsonPath("$.stockCount").isEqualTo(10).jsonPath("$.version").isEqualTo(1);
        receive(id, Map.of("quantity", 5, "requestKey", "receive-1b", "reason", "Late delivery"))
                .expectStatus().isOk()
                .expectBody().jsonPath("$.stockCount").isEqualTo(15).jsonPath("$.version").isEqualTo(2);

        assertStock(id, 15, 2);
        assertThat(jdbc.queryForList("""
                SELECT quantity_change, resulting_count, reason, changed_by, request_key
                FROM stock_history WHERE product_id = ? AND movement_type = 'RECEIVED' ORDER BY history_id""", id))
                .containsExactly(
                        Map.of("quantity_change", 10, "resulting_count", 10, "reason", "Received stock",
                                "changed_by", "staff-1", "request_key", "receive-1a"),
                        Map.of("quantity_change", 5, "resulting_count", 15, "reason", "Late delivery",
                                "changed_by", "staff-1", "request_key", "receive-1b"));
    }

    @Test
    void acceptsTheSmallestAndLargestQuantity() {
        long id = createProduct("LIMITS-1");
        receive(id, 1, "limits-1a").expectStatus().isOk();
        receive(id, 1_000_000, "limits-1b").expectStatus().isOk();
        assertStock(id, 1_000_001, 2);
    }

    @Test
    void rejectedReceiptsChangeNothing() {
        long id = createProduct("REJECT-1");

        for (Object quantity : new Object[] {null, 0, -1, 5.5, 1_000_001}) {
            expectError(receive(id, body(quantity, "reject-1", null)), 400, "INVALID_QUANTITY", "quantity");
        }
        for (String key : new String[] {null, "", " ", "k".repeat(101), "a\0b"}) {
            expectError(receive(id, body(5, key, null)), 400, "REQUEST_KEY_REQUIRED", "requestKey");
        }
        expectError(receive(id, body(5, "reject-1", "r".repeat(501))), 400, "REASON_TOO_LONG", "reason");
        expectError(receive(id, body(5, "reject-1", "a\0b")), 400, "INVALID_REQUEST", "reason");
        expectError(api.post().uri("/v1/products/" + id + "/receipts")
                .contentType(MediaType.APPLICATION_JSON).body(body(5, "reject-1", null)).exchange(),
                400, "USER_ID_REQUIRED", null);

        assertStock(id, 0, 0);
        assertThat(countReceipts(id)).isZero();
    }

    @Test
    void simultaneousReceiptsAllSucceed() throws Exception {
        long id = createProduct("RACE-RECEIVE-1");
        receive(id, 10, "race-start").expectStatus().isOk();
        AtomicInteger delivery = new AtomicInteger();

        List<Integer> statuses = RunTogether.run(2, () ->
                status(receive(id, 5, "race-" + delivery.incrementAndGet())));

        assertThat(statuses).containsExactly(200, 200);
        assertStock(id, 20, 3);
        assertThat(countReceipts(id)).isEqualTo(3);
    }

    @Test
    void retryingAReceiptCountsItOnce() {
        long id = createProduct("RETRY-1");

        for (int attempt = 0; attempt < 2; attempt++) {
            receive(id, 5, "retry-1").expectStatus().isOk()
                    .expectBody().jsonPath("$.stockCount").isEqualTo(5).jsonPath("$.version").isEqualTo(1);
        }

        assertStock(id, 5, 1);
        assertThat(countReceipts(id)).isOne();
    }

    @Test
    void sameReceiptSentTwiceAtOnceCountsOnce() throws Exception {
        long id = createProduct("RETRY-2");

        List<Integer> statuses = RunTogether.run(2, () -> status(receive(id, 5, "retry-2")));

        assertThat(statuses).containsExactly(200, 200);
        assertStock(id, 5, 1);
        assertThat(countReceipts(id)).isOne();
    }

    @Test
    void rejectsAKeyUsedForADifferentReceipt() {
        long id = createProduct("REUSE-1");
        long otherId = createProduct("REUSE-2");
        receive(id, 5, "reuse-1").expectStatus().isOk();

        expectError(receive(id, 8, "reuse-1"), 409, "REQUEST_KEY_REUSED", "requestKey");
        expectError(receive(otherId, 5, "reuse-1"), 409, "REQUEST_KEY_REUSED", "requestKey");

        assertStock(id, 5, 1);
        assertStock(otherId, 0, 0);
    }

    @Test
    void sameKeyForTwoProductsAtOnceCountsForOnlyOne() throws Exception {
        List<Long> ids = List.of(createProduct("REUSE-3"), createProduct("REUSE-4"));
        AtomicInteger next = new AtomicInteger();

        List<Integer> statuses = RunTogether.run(2, () ->
                status(receive(ids.get(next.getAndIncrement()), 5, "reuse-3")));

        // The other is refused by the key check (409) or by the database's unique rule (500), depending on timing.
        assertThat(statuses).containsOnlyOnce(200);
        assertThat(jdbc.queryForObject("SELECT sum(stock_count) FROM stock WHERE product_id IN (?, ?)",
                Integer.class, ids.get(0), ids.get(1))).isEqualTo(5);
    }

    private long createProduct(String sku) {
        api.post().uri("/v1/products").header("X-User-Id", "staff-1").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sku", sku, "name", "Hammer")).exchange().expectStatus().isCreated();
        return jdbc.queryForObject("SELECT product_id FROM products WHERE sku = ?", Long.class, sku);
    }

    private RestTestClient.ResponseSpec receive(long id, int quantity, String requestKey) {
        return receive(id, body(quantity, requestKey, null));
    }

    private RestTestClient.ResponseSpec receive(long id, Map<String, Object> body) {
        return api.post().uri("/v1/products/" + id + "/receipts").header("X-User-Id", "staff-1")
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange();
    }

    private static Map<String, Object> body(Object quantity, String requestKey, String reason) {
        Map<String, Object> body = new HashMap<>();
        body.put("quantity", quantity);
        body.put("requestKey", requestKey);
        body.put("reason", reason);
        return body;
    }

    private static int status(RestTestClient.ResponseSpec response) {
        return response.returnResult().getStatus().value();
    }

    private void assertStock(long id, int count, long version) {
        assertThat(jdbc.queryForMap("SELECT stock_count, version FROM stock WHERE product_id = ?", id))
                .containsEntry("stock_count", count)
                .containsEntry("version", version);
    }

    private int countReceipts(long id) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM stock_history WHERE product_id = ? AND movement_type = 'RECEIVED'",
                Integer.class, id);
    }
}
