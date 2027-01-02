package com.example.erp.common;

/** Checks the unique key a client sends so that we can recognise a retry. */
public final class RequestKey {

    private static final int MAX_LENGTH = 100;

    private RequestKey() {
    }

    public static String require(String requestKey) {
        // PostgreSQL can't store the \0 character.
        if (requestKey == null || requestKey.isBlank() || requestKey.length() > MAX_LENGTH
                || requestKey.indexOf('\0') >= 0) {
            throw new ApiException(ErrorCode.REQUEST_KEY_REQUIRED,
                    "Send a unique request key of 1 to 100 characters, and reuse it when retrying.", "requestKey");
        }
        return requestKey;
    }
}
