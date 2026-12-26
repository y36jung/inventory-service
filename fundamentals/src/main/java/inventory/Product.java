package inventory;

import java.math.BigDecimal;

public record Product(String sku, String name, BigDecimal unitPrice) {

    public Product {
        Validation.assertProperString(sku, "sku");
        Validation.assertProperString(name, "name");
        unitPrice = Validation.assertReturnValidPrice(unitPrice);
    }
}
