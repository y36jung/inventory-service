package com.example.erp.common;

import org.springframework.http.HttpStatus;

/** Codes that client apps read. Renaming or removing one is a breaking API change. */
public enum ErrorCode {
    INVALID_REQUEST(HttpStatus.BAD_REQUEST),
    USER_ID_REQUIRED(HttpStatus.BAD_REQUEST),
    INVALID_PRODUCT(HttpStatus.BAD_REQUEST),
    PRODUCT_NOT_FOUND(HttpStatus.NOT_FOUND),
    SKU_ALREADY_EXISTS(HttpStatus.CONFLICT),
    INVALID_QUANTITY(HttpStatus.BAD_REQUEST),
    INVALID_COUNT(HttpStatus.BAD_REQUEST),
    REASON_REQUIRED(HttpStatus.BAD_REQUEST),
    REASON_TOO_LONG(HttpStatus.BAD_REQUEST),
    VERSION_REQUIRED(HttpStatus.BAD_REQUEST),
    STOCK_VERSION_CONFLICT(HttpStatus.CONFLICT),
    REQUEST_KEY_REQUIRED(HttpStatus.BAD_REQUEST),
    REQUEST_KEY_REUSED(HttpStatus.CONFLICT),
    INSUFFICIENT_COUNT(HttpStatus.CONFLICT),
    INVALID_ORDER_FORMAT(HttpStatus.BAD_REQUEST),
    DUPLICATE_PRODUCT_ORDER(HttpStatus.BAD_REQUEST),
    ENDPOINT_NOT_FOUND(HttpStatus.NOT_FOUND),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
