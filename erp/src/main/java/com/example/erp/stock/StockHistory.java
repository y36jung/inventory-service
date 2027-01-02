package com.example.erp.stock;

import com.example.erp.common.Timestamps;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** One stock movement. There is no way to change an entry once it is created. */
@Entity
@Table(name = "stock_history")
class StockHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long historyId;
    private Long productId;
    @Enumerated(EnumType.STRING)
    private MovementType movementType;
    private int quantityChange;
    private int resultingCount;
    private String reason;
    private String changedBy;
    private Instant createdAt;
    private String requestKey;
    private Long orderId;

    /** JPA needs an empty constructor. */
    protected StockHistory() {
    }

    static StockHistory productCreated(Long productId, String userId) {
        StockHistory entry = new StockHistory();
        entry.productId = productId;
        entry.movementType = MovementType.PRODUCT_CREATED;
        entry.quantityChange = 0;
        entry.resultingCount = 0;
        entry.reason = "Product created";
        entry.changedBy = userId;
        entry.createdAt = Timestamps.now();
        return entry;
    }

    /** Pass the stock after the receipt, so the entry records the resulting count. */
    static StockHistory received(Stock updated, int quantity, String reason, String userId, String requestKey) {
        StockHistory entry = new StockHistory();
        entry.productId = updated.getProductId();
        entry.movementType = MovementType.RECEIVED;
        entry.quantityChange = quantity;
        entry.resultingCount = updated.getStockCount();
        entry.reason = reason;
        entry.changedBy = userId;
        entry.createdAt = updated.getLastUpdated();
        entry.requestKey = requestKey;
        return entry;
    }

    /** Pass the stock after the correction, so the entry records the resulting count. */
    static StockHistory corrected(Stock updated, int change, String reason, String userId) {
        StockHistory entry = new StockHistory();
        entry.productId = updated.getProductId();
        entry.movementType = MovementType.CORRECTED;
        entry.quantityChange = change;
        entry.resultingCount = updated.getStockCount();
        entry.reason = reason;
        entry.changedBy = userId;
        entry.createdAt = updated.getLastUpdated();
        return entry;
    }

    /** Pass the stock after the order, so the entry records the resulting count. */
    static StockHistory ordered(Stock updated, int quantity, String userId, long orderId) {
        StockHistory entry = new StockHistory();
        entry.productId = updated.getProductId();
        entry.movementType = MovementType.ORDERED;
        entry.quantityChange = -quantity;
        entry.resultingCount = updated.getStockCount();
        entry.reason = "Ordered";
        entry.changedBy = userId;
        entry.createdAt = updated.getLastUpdated();
        entry.orderId = orderId;
        return entry;
    }

    StockHistoryResponse.Entry toEntry() {
        return new StockHistoryResponse.Entry(historyId, movementType, quantityChange, resultingCount,
                reason, changedBy, createdAt);
    }

    boolean isReceiptOf(long productId, int quantity) {
        return this.productId == productId && this.quantityChange == quantity;
    }
}
