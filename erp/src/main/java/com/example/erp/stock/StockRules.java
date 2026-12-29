package com.example.erp.stock;

import com.example.erp.common.ApiException;
import com.example.erp.common.ErrorCode;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;

/** Checks stock values before anything is changed. */
final class StockRules {

    private static final int MAX_QUANTITY = 1_000_000;
    /** The largest number the stock_count column can hold. */
    private static final int MAX_COUNT = Integer.MAX_VALUE;
    private static final int MAX_KEY_LENGTH = 100;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_REASON_LENGTH = 500;
    private static final String DEFAULT_RECEIPT_REASON = "Received stock";

    private StockRules() {
    }

    static int checkQuantity(BigDecimal quantity) {
        if (!isWholeNumber(quantity, 1, MAX_QUANTITY)) {
            throw new ApiException(ErrorCode.INVALID_QUANTITY,
                    "The quantity must be a whole number from 1 to 1,000,000.", "quantity");
        }
        return quantity.intValueExact();
    }

    static int checkNewCount(BigDecimal newCount) {
        if (!isWholeNumber(newCount, 0, MAX_COUNT)) {
            throw new ApiException(ErrorCode.INVALID_COUNT,
                    "The count must be a whole number, 0 or more.", "newCount");
        }
        return newCount.intValueExact();
    }

    static long checkVersion(Long version) {
        if (version == null) {
            throw new ApiException(ErrorCode.VERSION_REQUIRED,
                    "Send the version you got when you loaded the stock.", "version");
        }
        return version;
    }

    static String checkRequestKey(String requestKey) {
        if (requestKey == null || requestKey.isBlank() || requestKey.length() > MAX_KEY_LENGTH
                || hasNullCharacter(requestKey)) {
            throw new ApiException(ErrorCode.REQUEST_KEY_REQUIRED,
                    "Send a unique request key of 1 to 100 characters, and reuse it when retrying.", "requestKey");
        }
        return requestKey;
    }

    /** The reason is optional for receipts. */
    static String checkReceiptReason(String reason) {
        return reason == null || reason.isBlank() ? DEFAULT_RECEIPT_REASON : checkReasonText(reason);
    }

    static String checkCorrectionReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ApiException(ErrorCode.REASON_REQUIRED, "Enter a reason for the correction.", "reason");
        }
        return checkReasonText(reason);
    }

    private static String checkReasonText(String reason) {
        if (reason.length() > MAX_REASON_LENGTH) {
            throw new ApiException(ErrorCode.REASON_TOO_LONG,
                    "The reason can't be longer than 500 characters.", "reason");
        }
        if (hasNullCharacter(reason)) {
            throw new ApiException(ErrorCode.INVALID_REQUEST,
                    "The reason contains a character that can't be saved.", "reason");
        }
        return reason;
    }

    static Pageable checkPage(int page, int size) {
        if (page < 0) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "The page must be 0 or more.", "page");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "The size must be from 1 to 100.", "size");
        }
        return PageRequest.of(page, size);
    }

    private static boolean isWholeNumber(BigDecimal value, int min, int max) {
        return value != null
                && value.compareTo(BigDecimal.valueOf(min)) >= 0
                && value.compareTo(BigDecimal.valueOf(max)) <= 0
                && value.stripTrailingZeros().scale() <= 0;
    }

    /** PostgreSQL can't store this character. */
    private static boolean hasNullCharacter(String text) {
        return text.indexOf('\0') >= 0;
    }
}
