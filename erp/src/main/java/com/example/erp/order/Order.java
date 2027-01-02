package com.example.erp.order;

import com.example.erp.common.Timestamps;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** An accepted order. Rejected orders aren't saved. */
@Entity
@Table(name = "orders")
class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long orderId;
    private String userId;
    private String requestKey;
    private Instant createdAt;

    /** Saved in order_items, one row per product, whenever the order is saved. */
    @ElementCollection
    @CollectionTable(name = "order_items", joinColumns = @JoinColumn(name = "order_id"))
    private List<OrderItem> items;

    /** JPA needs an empty constructor. */
    protected Order() {
    }

    Order(String userId, String requestKey, List<OrderItem> items) {
        this.userId = userId;
        this.requestKey = requestKey;
        this.items = new ArrayList<>(items);
        this.createdAt = Timestamps.now();
    }

    Long getOrderId() {
        return orderId;
    }

    String getUserId() {
        return userId;
    }

    List<OrderItem> getItems() {
        return items;
    }
}
