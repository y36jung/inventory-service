package com.example.erp.product;

import java.time.Instant;

record ProductResponse(Long productId, String sku, String name, Instant createdAt, Instant updatedAt) {

    static ProductResponse from(Product product) {
        return new ProductResponse(product.getProductId(), product.getSku(), product.getName(),
                product.getCreatedAt(), product.getUpdatedAt());
    }
}
