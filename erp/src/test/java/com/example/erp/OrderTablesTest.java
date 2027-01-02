package com.example.erp;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Checks the database's own rules for orders, using the service's login. */
class OrderTablesTest extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void savesAnOrderWithSeveralProducts() {
        long drill = addProduct("ORDER-DB-DRILL");
        long hammer = addProduct("ORDER-DB-HAMMER");
        long order = addOrder("order-db-several");

        addItem(order, drill, 2);
        addItem(order, hammer, 1);
        addHistory(drill, "ORDERED", -2, order);
        addHistory(hammer, "ORDERED", -1, order);

        assertThat(count("order_items", order)).isEqualTo(2);
        assertThat(count("stock_history", order)).isEqualTo(2);
    }

    @Test
    void refusesARepeatedRequestKey() {
        addOrder("order-db-repeat");

        assertThatThrownBy(() -> addOrder("order-db-repeat")).hasMessageContaining("orders_request_key_key");
    }

    @Test
    void refusesAnOrderWithoutARequestKey() {
        assertThatThrownBy(() -> addOrder(null)).hasMessageContaining("null value in column \"request_key\"");
    }

    @Test
    void refusesTheSameProductTwiceInOneOrder() {
        long product = addProduct("ORDER-DB-TWICE");
        long order = addOrder("order-db-twice");
        addItem(order, product, 2);

        assertThatThrownBy(() -> addItem(order, product, 1)).hasMessageContaining("order_items_pkey");
    }

    @Test
    void refusesAQuantityOutsideOneToAMillion() {
        long product = addProduct("ORDER-DB-QUANTITY");
        long order = addOrder("order-db-quantity");

        for (int quantity : new int[] {-1, 0, 1_000_001}) {
            assertThatThrownBy(() -> addItem(order, product, quantity))
                    .hasMessageContaining("order_items_quantity_check");
        }
    }

    @Test
    void refusesAnItemForAnUnknownProductOrOrder() {
        long product = addProduct("ORDER-DB-UNKNOWN");
        long order = addOrder("order-db-unknown");

        assertThatThrownBy(() -> addItem(order, 0, 1)).hasMessageContaining("order_items_product_id_fkey");
        assertThatThrownBy(() -> addItem(0, product, 1)).hasMessageContaining("order_items_order_id_fkey");
    }

    @Test
    void onlyOrderHistoryHasAnOrder() {
        long product = addProduct("ORDER-DB-HISTORY");
        long order = addOrder("order-db-history");

        assertThatThrownBy(() -> addHistory(product, "ORDERED", -1, null))
                .hasMessageContaining("stock_history_order_id_check");
        assertThatThrownBy(() -> addHistory(product, "CORRECTED", -1, order))
                .hasMessageContaining("stock_history_order_id_check");
    }

    @Test
    void serviceCannotChangeOrDeleteOrders() {
        for (String sql : new String[] {
                "UPDATE orders SET user_id = 'edited'", "DELETE FROM orders",
                "UPDATE order_items SET quantity = 1", "DELETE FROM order_items"}) {
            assertThatThrownBy(() -> jdbc.update(sql)).hasMessageContaining("permission denied");
        }
    }

    private long addProduct(String sku) {
        return jdbc.queryForObject("INSERT INTO products (sku, name) VALUES (?, 'Test') RETURNING product_id",
                Long.class, sku);
    }

    private long addOrder(String requestKey) {
        return jdbc.queryForObject("INSERT INTO orders (user_id, request_key) VALUES ('sam', ?) RETURNING order_id",
                Long.class, requestKey);
    }

    private void addItem(long order, long product, int quantity) {
        jdbc.update("INSERT INTO order_items (order_id, product_id, quantity) VALUES (?, ?, ?)",
                order, product, quantity);
    }

    private void addHistory(long product, String type, int change, Long order) {
        jdbc.update("""
                INSERT INTO stock_history
                    (product_id, movement_type, quantity_change, resulting_count, reason, changed_by, order_id)
                VALUES (?, ?, ?, 10, 'Test', 'sam', ?)""", product, type, change, order);
    }

    private int count(String table, long order) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE order_id = ?", Integer.class, order);
    }
}
