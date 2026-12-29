package com.example.erp.stock;

import java.math.BigDecimal;

/** quantity is a BigDecimal so that 5.5 can be rejected. An int would silently become 5. */
record ReceiveStockRequest(BigDecimal quantity, String requestKey, String reason) {
}
