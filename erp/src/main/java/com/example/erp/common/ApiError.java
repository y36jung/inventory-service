package com.example.erp.common;

import com.fasterxml.jackson.annotation.JsonInclude;

/** The body of every failed response. {@code field} and {@code productId} are left out when they don't apply. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(ErrorCode code, String message, String field, Long productId) {

    ApiError(ErrorCode code, String message, String field) {
        this(code, message, field, null);
    }
}
