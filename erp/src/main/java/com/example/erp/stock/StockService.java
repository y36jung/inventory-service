package com.example.erp.stock;

import com.example.erp.common.ApiException;
import com.example.erp.common.ErrorCode;
import com.example.erp.common.RequestKey;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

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

    @Transactional(readOnly = true)
    public StockResponse see(long productId) {
        return StockResponse.from(stock.findById(productId).orElseThrow(StockService::productNotFound));
    }

    /** Simultaneous receipts for one product wait their turn. A retry with the same key changes nothing. */
    @Transactional
    public StockResponse receive(long productId, ReceiveStockRequest request, String userId) {
        int quantity = StockRules.checkQuantity(request.quantity());
        String requestKey = RequestKey.require(request.requestKey());
        String reason = StockRules.checkReceiptReason(request.reason());

        Stock current = stock.findAndLock(productId).orElseThrow(StockService::productNotFound);

        // Look for a repeat only after getting the lock, so a retry sent at the same moment is seen too.
        Optional<StockHistory> earlier = history.findByRequestKey(requestKey);
        if (earlier.isPresent()) {
            if (!earlier.get().isReceiptOf(productId, quantity)) {
                throw requestKeyReused();
            }
            return StockResponse.from(current);
        }

        current.receive(quantity);
        stock.saveAndFlush(current);
        history.save(StockHistory.received(current, quantity, reason, userId, requestKey));
        return StockResponse.from(current);
    }

    /** Rejects the correction if anything has changed the stock since the user loaded it. */
    @Transactional
    public StockResponse correct(long productId, CorrectStockRequest request, String userId) {
        int newCount = StockRules.checkNewCount(request.newCount());
        String reason = StockRules.checkCorrectionReason(request.reason());
        long versionSeen = StockRules.checkVersion(request.version());

        // The lock means nothing can change the stock between comparing versions and saving.
        Stock current = stock.findAndLock(productId).orElseThrow(StockService::productNotFound);
        if (current.getVersion() != versionSeen) {
            throw new ApiException(ErrorCode.STOCK_VERSION_CONFLICT,
                    "The stock count changed after you loaded it. Reload and check again.", "version");
        }

        int change = newCount - current.getStockCount();
        current.correctTo(newCount);
        stock.saveAndFlush(current);
        history.save(StockHistory.corrected(current, change, reason, userId));
        return StockResponse.from(current);
    }

    /**
     * Locks a product's stock until the order's transaction ends, and rejects the order if there isn't enough.
     * Call it in ascending product ID order, or two orders could deadlock.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockAndCheck(long productId, int quantity) {
        Stock current = stock.findAndLock(productId).orElseThrow(() -> new ApiException(
                ErrorCode.PRODUCT_NOT_FOUND, "This product doesn't exist.", null, productId));
        if (current.getStockCount() < quantity) {
            throw new ApiException(ErrorCode.INSUFFICIENT_COUNT,
                    "There isn't enough stock for this order.", null, productId);
        }
    }

    /** Call lockAndCheck for every product in the order first. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void takeForOrder(long productId, int quantity, long orderId, String userId) {
        Stock current = stock.findAndLock(productId).orElseThrow(StockService::productNotFound);
        current.take(quantity);
        stock.saveAndFlush(current);
        history.save(StockHistory.ordered(current, quantity, userId, orderId));
    }

    @Transactional(readOnly = true)
    public StockHistoryResponse seeHistory(long productId, int page, int size) {
        Pageable wanted = StockRules.checkPage(page, size);
        if (!stock.existsById(productId)) {
            throw productNotFound();
        }
        return StockHistoryResponse.from(history.findByProductIdOrderByHistoryIdDesc(productId, wanted));
    }

    /** Every product has a stock row, so no row means no product. */
    private static ApiException productNotFound() {
        return new ApiException(ErrorCode.PRODUCT_NOT_FOUND, "This product doesn't exist.");
    }

    private static ApiException requestKeyReused() {
        return new ApiException(ErrorCode.REQUEST_KEY_REUSED,
                "This request key was already used for a different receipt.", "requestKey");
    }
}
