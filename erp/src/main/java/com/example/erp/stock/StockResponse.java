package com.example.erp.stock;

import java.time.Instant;

public record StockResponse(Long productId, int stockCount, Long version, Instant lastUpdated) {

    static StockResponse from(Stock stock) {
        return new StockResponse(stock.getProductId(), stock.getStockCount(), stock.getVersion(),
                stock.getLastUpdated());
    }
}
