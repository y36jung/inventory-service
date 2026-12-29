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
}
