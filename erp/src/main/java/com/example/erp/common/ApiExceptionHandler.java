package com.example.erp.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Turns every exception from a request into an {@link ApiError}. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> handleApiException(ApiException exception) {
        ApiError error = new ApiError(exception.getCode(), exception.getMessage(), exception.getField(),
                exception.getProductId());
        return ResponseEntity.status(exception.getCode().status())
                .contentType(MediaType.APPLICATION_JSON)
                .body(error);
    }

    /** Anything we didn't expect. The details go to the log, never to the client. */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handleUnexpected(Exception exception) {
        log.error("Unexpected error", exception);
        return ResponseEntity.status(ErrorCode.INTERNAL_ERROR.status())
                .contentType(MediaType.APPLICATION_JSON)
                .body(toError(ErrorCode.INTERNAL_ERROR.status()));
    }

    /** Spring's own request errors, such as broken JSON or an unknown path. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            log.error("Unexpected error", exception);
        }
        HttpHeaders jsonHeaders = new HttpHeaders();
        jsonHeaders.putAll(headers);
        jsonHeaders.setContentType(MediaType.APPLICATION_JSON);
        return super.handleExceptionInternal(exception, toError(status), jsonHeaders, status, request);
    }

    private static ApiError toError(HttpStatusCode status) {
        if (status.is5xxServerError()) {
            return new ApiError(ErrorCode.INTERNAL_ERROR, "Something went wrong on our side.", null);
        }
        return switch (status.value()) {
            case 404 -> new ApiError(ErrorCode.ENDPOINT_NOT_FOUND, "This endpoint doesn't exist.", null);
            case 405 -> new ApiError(ErrorCode.METHOD_NOT_ALLOWED, "This endpoint doesn't support that method.", null);
            case 415 -> new ApiError(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "Send the request body as JSON.", null);
            default -> new ApiError(ErrorCode.INVALID_REQUEST, "The request couldn't be read.", null);
        };
    }
}
