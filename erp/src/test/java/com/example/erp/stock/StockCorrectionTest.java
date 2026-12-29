package com.example.erp.stock;

import com.example.erp.IntegrationTest;
import com.example.erp.RunTogether;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class StockCorrectionTest extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void correctsStockUpAndDownAndRecordsWhy() {
        long id = createProduct("CORRECT-1");

        correct(id, 10, "First count", 0).expectStatus().isOk()
                .expectBody().jsonPath("$.stockCount").isEqualTo(10).jsonPath("$.version").isEqualTo(1);
        correct(id, 8, "Two were broken", 1).expectStatus().isOk()
                .expectBody().jsonPath("$.stockCount").isEqualTo(8).jsonPath("$.version").isEqualTo(2);

        assertStock(id, 8, 2);
        assertThat(jdbc.queryForList("""
                SELECT quantity_change, resulting_count, reason, changed_by
                FROM stock_history WHERE product_id = ? AND movement_type = 'CORRECTED' ORDER BY history_id""", id))
                .containsExactly(
                        Map.of("quantity_change", 10, "resulting_count", 10, "reason", "First count",
                                "changed_by", "staff-1"),
                        Map.of("quantity_change", -2, "resulting_count", 8, "reason", "Two were broken",
                                "changed_by", "staff-1"));
    }

    @Test
    void savesACorrectionThatMatchesTheCurrentCount() {
        long id = createProduct("CORRECT-SAME");

        correct(id, 0, "Checked the shelf", 0).expectStatus().isOk();

        assertStock(id, 0, 1);
        assertThat(jdbc.queryForObject(
                "SELECT quantity_change FROM stock_history WHERE product_id = ? AND movement_type = 'CORRECTED'",
                Integer.class, id)).isZero();
    }

    /** Staff A and B both load version 1. A corrects it, then B submits a minute later. */
    @Test
    void rejectsACorrectionBasedOnAnOutdatedCount() {
        long id = createProduct("CORRECT-OLD");
        receive(id, 10, "correct-old-1").expectStatus().isOk();
        correct(id, 8, "A counted 8", 1).expectStatus().isOk();

        expectError(correct(id, 12, "B counted 12", 1), 409, "STOCK_VERSION_CONFLICT", "version");

        assertStock(id, 8, 2);
        assertThat(countCorrections(id)).isOne();
    }

    @Test
    void rejectsACorrectionIfStockWasReceivedSince() {
        long id = createProduct("CORRECT-RECEIVED");
        receive(id, 5, "correct-received-1").expectStatus().isOk();

        expectError(correct(id, 3, "Counted 3", 0), 409, "STOCK_VERSION_CONFLICT", "version");

        assertStock(id, 5, 1);
    }

    @Test
    void onlyOneOfTwoSimultaneousCorrectionsSucceeds() throws Exception {
        long id = createProduct("CORRECT-RACE");
        AtomicInteger count = new AtomicInteger(20);

        List<Integer> statuses = RunTogether.run(2, () ->
                status(correct(id, count.incrementAndGet(), "Counted", 0)));

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(countCorrections(id)).isOne();
        assertThat(jdbc.queryForObject("SELECT version FROM stock WHERE product_id = ?", Long.class, id)).isOne();
    }

    /** Either may go first. The receipt always counts, and the correction never overwrites it. */
    @Test
    void simultaneousReceiptIsNeverLost() throws Exception {
        long id = createProduct("CORRECT-VS-RECEIVE");
        AtomicInteger turn = new AtomicInteger();

        List<Integer> statuses = RunTogether.run(2, () -> turn.getAndIncrement() == 0
                ? status(correct(id, 12, "Counted 12", 0))
                : status(receive(id, 5, "correct-vs-receive")));

        boolean correctionWentFirst = !statuses.contains(409);
        assertThat(statuses).containsOnly(correctionWentFirst ? new Integer[] {200} : new Integer[] {200, 409});
        assertStock(id, correctionWentFirst ? 17 : 5, correctionWentFirst ? 2 : 1);
    }

    @Test
    void rejectedCorrectionsChangeNothing() {
        long id = createProduct("CORRECT-REJECT");

        for (Object count : new Object[] {null, -1, 5.5, 2_147_483_648L}) {
            expectError(correct(id, body(count, "Counted", 0)), 400, "INVALID_COUNT", "newCount");
        }
        for (String reason : new String[] {null, "", "  "}) {
            expectError(correct(id, body(5, reason, 0)), 400, "REASON_REQUIRED", "reason");
        }
        expectError(correct(id, body(5, "r".repeat(501), 0)), 400, "REASON_TOO_LONG", "reason");
        expectError(correct(id, body(5, "Counted", null)), 400, "VERSION_REQUIRED", "version");
        expectError(api.post().uri("/v1/products/" + id + "/corrections")
                .contentType(MediaType.APPLICATION_JSON).body(body(5, "Counted", 0)).exchange(),
                400, "USER_ID_REQUIRED", null);

        assertStock(id, 0, 0);
        assertThat(countCorrections(id)).isZero();
    }

    @Test
    void cannotCorrectAProductThatDoesNotExist() {
        expectError(correct(999_999, 5, "Counted", 0), 404, "PRODUCT_NOT_FOUND", null);
    }

    private long createProduct(String sku) {
        post("/v1/products", Map.of("sku", sku, "name", "Hammer")).expectStatus().isCreated();
        return jdbc.queryForObject("SELECT product_id FROM products WHERE sku = ?", Long.class, sku);
    }

    private RestTestClient.ResponseSpec receive(long id, int quantity, String requestKey) {
        return post("/v1/products/" + id + "/receipts", Map.of("quantity", quantity, "requestKey", requestKey));
    }

    private RestTestClient.ResponseSpec correct(long id, int newCount, String reason, long version) {
        return correct(id, body(newCount, reason, version));
    }

    private RestTestClient.ResponseSpec correct(long id, Map<String, Object> body) {
        return post("/v1/products/" + id + "/corrections", body);
    }

    private RestTestClient.ResponseSpec post(String path, Map<String, Object> body) {
        return api.post().uri(path).header("X-User-Id", "staff-1")
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange();
    }

    private static Map<String, Object> body(Object newCount, String reason, Object version) {
        Map<String, Object> body = new HashMap<>();
        body.put("newCount", newCount);
        body.put("reason", reason);
        body.put("version", version);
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

    private int countCorrections(long id) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM stock_history WHERE product_id = ? AND movement_type = 'CORRECTED'",
                Integer.class, id);
    }
}
