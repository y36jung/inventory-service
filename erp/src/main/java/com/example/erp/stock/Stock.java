package com.example.erp.stock;

import com.example.erp.common.Timestamps;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

@Entity
@Table(name = "stock")
class Stock {

    @Id
    private Long productId;
    private int stockCount;
    /** JPA increases this on every change. It is empty until the row is first saved. */
    @Version
    private Long version;
    private Instant lastUpdated;

    /** JPA needs an empty constructor. */
    protected Stock() {
    }

    /** New stock always starts at 0. */
    Stock(Long productId) {
        this.productId = productId;
        this.stockCount = 0;
        this.lastUpdated = Timestamps.now();
    }

    void receive(int quantity) {
        // addExact fails instead of wrapping round to a negative number.
        this.stockCount = Math.addExact(stockCount, quantity);
        this.lastUpdated = Timestamps.now();
    }

    void take(int quantity) {
        this.stockCount = stockCount - quantity;
        this.lastUpdated = Timestamps.now();
    }

    void correctTo(int newCount) {
        this.stockCount = newCount;
        this.lastUpdated = Timestamps.now();
    }

    Long getProductId() {
        return productId;
    }

    int getStockCount() {
        return stockCount;
    }

    Long getVersion() {
        return version;
    }

    Instant getLastUpdated() {
        return lastUpdated;
    }
}
