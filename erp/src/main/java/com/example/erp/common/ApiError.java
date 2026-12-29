package com.example.erp.common;

import com.fasterxml.jackson.annotation.JsonInclude;

/** The body of every failed response. {@code field} is left out when no single field is at fault. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(ErrorCode code, String message, String field) {
}
