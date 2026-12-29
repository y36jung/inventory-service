package com.example.erp.common;

/** Reads the header that says who is making a change. Every write needs it. */
public final class UserId {

    public static final String HEADER = "X-User-Id";
    private static final int MAX_LENGTH = 100;

    private UserId() {
    }

    public static String require(String headerValue) {
        if (headerValue == null || headerValue.isBlank() || headerValue.length() > MAX_LENGTH) {
            throw new ApiException(ErrorCode.USER_ID_REQUIRED,
                    "Send a user ID of 1 to 100 characters in the X-User-Id header.");
        }
        return headerValue;
    }
}
