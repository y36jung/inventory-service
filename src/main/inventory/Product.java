package src.main.inventory;

import java.math.BigDecimal;

public record Product(String sku, String name, BigDecimal unitPrice) { }
