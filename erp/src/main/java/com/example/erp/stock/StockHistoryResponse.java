package com.example.erp.stock;

import org.springframework.data.domain.Slice;

import java.time.Instant;
import java.util.List;

/** One page of a product's stock history, newest first. */
record StockHistoryResponse(List<Entry> entries, int page, int size, boolean hasMore) {

    record Entry(Long historyId, MovementType movementType, int quantityChange, int resultingCount,
                 String reason, String changedBy, Instant createdAt) {
    }

    static StockHistoryResponse from(Slice<StockHistory> found) {
        List<Entry> entries = found.map(StockHistory::toEntry).getContent();
        return new StockHistoryResponse(entries, found.getNumber(), found.getSize(), found.hasNext());
    }
}
