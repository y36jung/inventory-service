package com.example.erp.order;

import java.math.BigDecimal;
import java.util.List;

record PlaceOrderRequest(List<Item> order, String requestKey) {

    /** quantity is a BigDecimal so that 5.5 can be rejected. An int would silently become 5. */
    record Item(Long productId, BigDecimal quantity) {
    }
}
