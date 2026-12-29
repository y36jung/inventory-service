package com.example.erp.stock;

import java.math.BigDecimal;

/** version is the one the user saw when they loaded the stock. */
record CorrectStockRequest(BigDecimal newCount, String reason, Long version) {
}
