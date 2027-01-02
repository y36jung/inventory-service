package com.example.erp.common;

/**
 * Throw this, or a subclass, to reject a request. It is unchecked, so Spring rolls back the
 * transaction. The message is sent to the client, so keep internal details out of it.
 */
public class ApiException extends RuntimeException {

    private final ErrorCode code;
    private final String field;
    private final Long productId;

    public ApiException(ErrorCode code, String message) {
        this(code, message, null);
    }

    public ApiException(ErrorCode code, String message, String field) {
        this(code, message, field, null);
    }

    /** Use this when one product in the request is the problem. */
    public ApiException(ErrorCode code, String message, String field, Long productId) {
        super(message);
        this.code = code;
        this.field = field;
        this.productId = productId;
    }

    public ErrorCode getCode() {
        return code;
    }

    public String getField() {
        return field;
    }

    public Long getProductId() {
        return productId;
    }
}
