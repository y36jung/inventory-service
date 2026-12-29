package com.example.erp.stock;

import com.example.erp.common.ApiException;
import com.example.erp.common.ErrorCode;

import java.math.BigDecimal;

/** Checks stock values before anything is changed. */
final class StockRules {

    private static final BigDecimal MAX_QUANTITY = BigDecimal.valueOf(1_000_000);
    private static final int MAX_KEY_LENGTH = 100;
    private static final int MAX_REASON_LENGTH = 500;
    private static final String DEFAULT_RECEIPT_REASON = "Received stock";

    private StockRules() {
    }

    static int checkQuantity(BigDecimal quantity) {
        if (quantity == null
                || quantity.compareTo(BigDecimal.ONE) < 0
                || quantity.compareTo(MAX_QUANTITY) > 0
                || quantity.stripTrailingZeros().scale() > 0) {
            throw new ApiException(ErrorCode.INVALID_QUANTITY,
                    "The quantity must be a whole number from 1 to 1,000,000.", "quantity");
        }
        return quantity.intValueExact();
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

    /** PostgreSQL can't store this character. */
    private static boolean hasNullCharacter(String text) {
        return text.indexOf('\0') >= 0;
    }
}
