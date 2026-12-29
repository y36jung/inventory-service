package com.example.erp.product;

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

import static org.assertj.core.api.Assertions.assertThat;

class ProductApiTest extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void createsAProduct() {
        create("CREATE-1", "Small hammer")
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.productId").isNumber()
                .jsonPath("$.sku").isEqualTo("CREATE-1")
                .jsonPath("$.name").isEqualTo("Small hammer")
                .jsonPath("$.createdAt").exists()
                .jsonPath("$.updatedAt").exists();
    }

    @Test
    void newProductStartsWithZeroStockAndOneHistoryEntry() {
        long id = createdId("START-1");

        assertThat(jdbc.queryForMap("SELECT stock_count, version FROM stock WHERE product_id = ?", id))
                .containsEntry("stock_count", 0)
                .containsEntry("version", 0L);
        assertThat(jdbc.queryForList("""
                SELECT movement_type, quantity_change, resulting_count, reason, changed_by
                FROM stock_history WHERE product_id = ?""", id))
                .containsExactly(Map.of(
                        "movement_type", "PRODUCT_CREATED",
                        "quantity_change", 0,
                        "resulting_count", 0,
                        "reason", "Product created",
                        "changed_by", "staff-1"));
    }

    @Test
    void savesSkuInCapitals() {
        create("lower-1", "Hammer").expectStatus().isCreated()
                .expectBody().jsonPath("$.sku").isEqualTo("LOWER-1");
    }

    @Test
    void rejectsADuplicateSkuEvenInLowercase() {
        create("DUPLICATE-1", "Hammer").expectStatus().isCreated();

        expectError(create("duplicate-1", "Copy"), 409, "SKU_ALREADY_EXISTS", "sku");
    }

    @Test
    void onlyOneOfTwoSimultaneousCreatesSucceeds() throws Exception {
        List<Integer> statuses = RunTogether.run(2, () ->
                create("RACE-1", "Hammer").returnResult().getStatus().value());

        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM products WHERE sku = 'RACE-1'", Integer.class)).isOne();
    }

    @Test
    void rejectsAnInvalidSku() {
        for (String sku : new String[] {null, "", "  ", "A/B", "A B", "HAMMER-ß", "A".repeat(65)}) {
            expectError(create(sku, "Hammer"), 400, "INVALID_PRODUCT", "sku");
        }
    }

    @Test
    void rejectsAnInvalidName() {
        for (String name : new String[] {null, "", "  ", "\0", "a".repeat(201)}) {
            expectError(create("BAD-NAME-1", name), 400, "INVALID_PRODUCT", "name");
        }
    }

    @Test
    void acceptsTheLongestSkuAndName() {
        create("L".repeat(64), "a".repeat(200)).expectStatus().isCreated();
    }

    @Test
    void renamesAProductWithoutTouchingStock() {
        long id = createdId("RENAME-1");

        rename(id, "New name").expectStatus().isOk()
                .expectBody()
                .jsonPath("$.name").isEqualTo("New name")
                .jsonPath("$.sku").isEqualTo("RENAME-1");

        assertThat(jdbc.queryForObject("SELECT name FROM products WHERE product_id = ?", String.class, id))
                .isEqualTo("New name");
        assertThat(jdbc.queryForObject("SELECT version FROM stock WHERE product_id = ?", Long.class, id)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM stock_history WHERE product_id = ?", Integer.class, id))
                .isOne();
    }

    @Test
    void rejectedRenameKeepsTheOldName() {
        long id = createdId("RENAME-2");

        expectError(rename(id, " "), 400, "INVALID_PRODUCT", "name");

        assertThat(jdbc.queryForObject("SELECT name FROM products WHERE product_id = ?", String.class, id))
                .isEqualTo("Hammer");
    }

    @Test
    void cannotRenameAProductThatDoesNotExist() {
        expectError(rename(999_999, "Hammer"), 404, "PRODUCT_NOT_FOUND", null);
    }

    @Test
    void writesNeedAUserId() {
        long id = createdId("NO-USER-1");

        for (String userId : new String[] {null, " ", "u".repeat(101)}) {
            expectError(send(api.post().uri("/v1/products"), userId, body("NO-USER-2", "Hammer")),
                    400, "USER_ID_REQUIRED", null);
            expectError(send(api.put().uri("/v1/products/" + id), userId, body(null, "Hammer")),
                    400, "USER_ID_REQUIRED", null);
        }
    }

    private long createdId(String sku) {
        create(sku, "Hammer").expectStatus().isCreated();
        return jdbc.queryForObject("SELECT product_id FROM products WHERE sku = ?", Long.class, sku);
    }

    private RestTestClient.ResponseSpec create(String sku, String name) {
        return send(api.post().uri("/v1/products"), "staff-1", body(sku, name));
    }

    private RestTestClient.ResponseSpec rename(long id, String name) {
        return send(api.put().uri("/v1/products/" + id), "staff-1", body(null, name));
    }

    private static RestTestClient.ResponseSpec send(
            RestTestClient.RequestBodySpec request, String userId, Map<String, Object> body) {
        if (userId != null) {
            request.header("X-User-Id", userId);
        }
        return request.contentType(MediaType.APPLICATION_JSON).body(body).exchange();
    }

    private static Map<String, Object> body(String sku, String name) {
        Map<String, Object> body = new HashMap<>();
        if (sku != null) {
            body.put("sku", sku);
        }
        if (name != null) {
            body.put("name", name);
        }
        return body;
    }

    private static void expectError(RestTestClient.ResponseSpec response, int status, String code, String field) {
        var body = response.expectStatus().isEqualTo(status).expectBody().jsonPath("$.code").isEqualTo(code);
        if (field == null) {
            body.jsonPath("$.field").doesNotExist();
        } else {
            body.jsonPath("$.field").isEqualTo(field);
        }
    }
}
