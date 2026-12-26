package inventory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public class Validation {

    private Validation() { };

    public static void assertProperString(String str, String fieldName) {
        Objects.requireNonNull(str, "%s cannot be null".formatted(fieldName));
        if (str.isBlank()) throw new IllegalArgumentException("%s: \"%s\" must be a non-blank string".formatted(fieldName, str));
    }

    public static void assertQuantity(int quantity) {
        if (quantity <= 0) throw new IllegalArgumentException("quantity: %d must be a positive value".formatted(quantity));
    }

    // Throws error if unit price is:
    // - null
    // - not postiive (negative or zero)
    // - more than 4 decimal places
    // Returns: unitPrice padded to 4 decimal places if necessary
    public static BigDecimal assertReturnValidPrice(BigDecimal unitPrice) {
        Objects.requireNonNull(unitPrice, "unitPrice cannot be null");
        if (unitPrice.signum() <= 0) throw new IllegalArgumentException("unitPrice: " + unitPrice.toString() + " must be a positive number");
        if (unitPrice.scale() > 4) throw new IllegalArgumentException("unitPrice: " + unitPrice.toString() + " must be at most 4 decimal places");
        return unitPrice.setScale(4, RoundingMode.UNNECESSARY);
    }
}
