package com.example.erp.product;

import com.example.erp.common.ApiException;
import com.example.erp.common.ErrorCode;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** Checks product values before anything is saved. The database has the same rules as a safety net. */
final class ProductRules {

    private static final Pattern SKU = Pattern.compile("[A-Za-z0-9-]{1,64}");
    private static final int MAX_NAME_LENGTH = 200;

    private ProductRules() {
    }

    /** Returns the SKU in capitals, which is the only form we store. */
    static String checkSku(String sku) {
        return normalizeSku(sku).orElseThrow(() ->
                new ApiException(ErrorCode.INVALID_PRODUCT, "The SKU must be 1 to 64 letters, numbers or dashes.", "sku"));
    }

    /** Empty if this could never be one of our SKUs. */
    static Optional<String> normalizeSku(String sku) {
        if (sku == null || !SKU.matcher(sku).matches()) {
            return Optional.empty();
        }
        return Optional.of(sku.toUpperCase(Locale.ROOT));
    }

    static String checkName(String name) {
        // PostgreSQL can't store the null character, so reject it here instead of failing later.
        if (name == null || name.isBlank() || name.length() > MAX_NAME_LENGTH || name.indexOf('\0') >= 0) {
            throw new ApiException(ErrorCode.INVALID_PRODUCT, "The name must be 1 to 200 characters.", "name");
        }
        return name;
    }
}
