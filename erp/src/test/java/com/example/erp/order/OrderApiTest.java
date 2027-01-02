package com.example.erp.order;

import com.example.erp.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OrderApiTest extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void acceptsAnOrderForSeveralProducts() {
        long drill = createProduct("ORDER-DRILL", 100);
        long hammer = createProduct("ORDER-HAMMER", 50);

        place("order-several", item(hammer, 1), item(drill, 2)).expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.orderId").isNumber()
                .jsonPath("$.userId").isEqualTo("sam")
                .jsonPath("$.order.length()").isEqualTo(2)
                .jsonPath("$.order[0].productId").isEqualTo((int) drill)
                .jsonPath("$.order[0].quantity").isEqualTo(2)
                .jsonPath("$.order[1].productId").isEqualTo((int) hammer)
                .jsonPath("$.order[1].quantity").isEqualTo(1);

        assertStock(drill, 98);
        assertStock(hammer, 49);
        long orderId = jdbc.queryForObject(
                "SELECT order_id FROM orders WHERE request_key = 'order-several' AND user_id = 'sam'", Long.class);
        assertThat(jdbc.queryForList(
                "SELECT product_id, quantity FROM order_items WHERE order_id = ? ORDER BY product_id", orderId))
                .containsExactly(Map.of("product_id", drill, "quantity", 2), Map.of("product_id", hammer, "quantity", 1));
        assertThat(jdbc.queryForList("""
                SELECT product_id, movement_type, quantity_change, resulting_count, changed_by
                FROM stock_history WHERE order_id = ? ORDER BY product_id""", orderId))
                .containsExactly(
                        Map.of("product_id", drill, "movement_type", "ORDERED", "quantity_change", -2,
                                "resulting_count", 98, "changed_by", "sam"),
                        Map.of("product_id", hammer, "movement_type", "ORDERED", "quantity_change", -1,
                                "resulting_count", 49, "changed_by", "sam"));
    }

    @Test
    void acceptsAnOrderForTheLastUnits() {
        long id = createProduct("ORDER-LAST", 3);

        place("order-last", item(id, 3)).expectStatus().isCreated();

        assertStock(id, 0);
    }

    @Test
    void rejectsTheWholeOrderIfOneProductIsShort() {
        long enough = createProduct("ORDER-SHORT-A", 10);
        long tooFew = createProduct("ORDER-SHORT-B", 3);

        expectProductError(place("order-short", item(enough, 1), item(tooFew, 4)), 409, "INSUFFICIENT_COUNT", tooFew);

        assertStock(enough, 10);
        assertStock(tooFew, 3);
        assertNotSaved("order-short");
    }

    @Test
    void namesOnlyTheFirstShortProduct() {
        long lower = createProduct("ORDER-FIRST-A", 0);
        long higher = createProduct("ORDER-FIRST-B", 0);

        expectProductError(place("order-first", item(higher, 1), item(lower, 1)), 409, "INSUFFICIENT_COUNT", lower);
    }

    @Test
    void rejectsAnUnknownProduct() {
        long id = createProduct("ORDER-UNKNOWN", 10);

        expectProductError(place("order-unknown", item(id, 1), item(999_999, 1)), 404, "PRODUCT_NOT_FOUND", 999_999);

        assertStock(id, 10);
        assertNotSaved("order-unknown");
    }

    @Test
    void rejectsInvalidRequests() {
        long id = createProduct("ORDER-INVALID", 10);

        for (Object quantity : new Object[] {null, 0, -1, 5.5, 1_000_001}) {
            expectProductError(place("order-invalid", item(id, quantity)), 400, "INVALID_QUANTITY", id);
        }
        expectProductError(place("order-invalid", item(id, 1), item(id, 2)), 400, "DUPLICATE_PRODUCT_ORDER", id);
        expectError(place("order-invalid"), 400, "INVALID_ORDER_FORMAT", "order");
        expectError(place("order-invalid", item(null, 1)), 400, "INVALID_ORDER_FORMAT", "order");
        expectError(send("sam", Map.of("requestKey", "order-invalid")), 400, "INVALID_ORDER_FORMAT", "order");
        expectError(send("sam", Map.of("requestKey", "order-invalid", "order", "drill")), 400, "INVALID_REQUEST", null);
        for (String key : new String[] {null, "", " ", "k".repeat(101), "a\0b"}) {
            expectError(place(key, item(id, 1)), 400, "REQUEST_KEY_REQUIRED", "requestKey");
        }
        expectError(send(null, body("order-invalid", item(id, 1))), 400, "USER_ID_REQUIRED", null);

        assertStock(id, 10);
        assertNotSaved("order-invalid");
    }

    private long createProduct(String sku, int stockCount) {
        api.post().uri("/v1/products").header("X-User-Id", "staff-1").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sku", sku, "name", "Test")).exchange().expectStatus().isCreated();
        long id = jdbc.queryForObject("SELECT product_id FROM products WHERE sku = ?", Long.class, sku);
        jdbc.update("UPDATE stock SET stock_count = ? WHERE product_id = ?", stockCount, id);
        return id;
    }

    @SafeVarargs
    private RestTestClient.ResponseSpec place(String requestKey, Map<String, Object>... items) {
        return send("sam", body(requestKey, items));
    }

    private RestTestClient.ResponseSpec send(String userId, Map<String, Object> body) {
        var request = api.post().uri("/v1/orders").contentType(MediaType.APPLICATION_JSON);
        if (userId != null) {
            request.header("X-User-Id", userId);
        }
        return request.body(body).exchange();
    }

    // HashMap because Map.of doesn't allow null values.
    @SafeVarargs
    private static Map<String, Object> body(String requestKey, Map<String, Object>... items) {
        Map<String, Object> body = new HashMap<>();
        body.put("requestKey", requestKey);
        body.put("order", new ArrayList<>(List.of(items)));
        return body;
    }

    private static Map<String, Object> item(Object productId, Object quantity) {
        Map<String, Object> item = new HashMap<>();
        item.put("productId", productId);
        item.put("quantity", quantity);
        return item;
    }

    private static void expectProductError(RestTestClient.ResponseSpec response, int status, String code, long id) {
        response.expectStatus().isEqualTo(status).expectBody()
                .jsonPath("$.code").isEqualTo(code).jsonPath("$.productId").isEqualTo((int) id);
    }

    private void assertStock(long id, int expected) {
        assertThat(jdbc.queryForObject("SELECT stock_count FROM stock WHERE product_id = ?", Integer.class, id))
                .isEqualTo(expected);
    }

    private void assertNotSaved(String requestKey) {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM orders WHERE request_key = ?", Integer.class, requestKey))
                .isZero();
    }
}
