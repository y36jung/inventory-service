package com.example.erp.stock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The only class that changes stock. Every change saves a history entry in the same transaction. */
@Service
public class StockService {

    private final StockRepository stock;
    private final StockHistoryRepository history;

    StockService(StockRepository stock, StockHistoryRepository history) {
        this.stock = stock;
        this.history = history;
    }

    /** MANDATORY means it fails unless the caller already has a transaction, so it can't save without the product. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void startAtZero(Long productId, String userId) {
        stock.save(new Stock(productId));
        history.save(StockHistory.productCreated(productId, userId));
    }
}
