package com.example.erp.order;

import jakarta.persistence.Embeddable;

/** One product in an order. */
@Embeddable
record OrderItem(Long productId, int quantity) {
}
