package com.example.erp.product;

import com.example.erp.common.Timestamps;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "products")
class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long productId;
    private String sku;
    private String name;
    private Instant createdAt;
    private Instant updatedAt;

    /** JPA needs an empty constructor. */
    protected Product() {
    }

    Product(String sku, String name) {
        this.sku = sku;
        this.name = name;
        this.createdAt = Timestamps.now();
        this.updatedAt = this.createdAt;
    }

    void rename(String newName) {
        this.name = newName;
        this.updatedAt = Timestamps.now();
    }

    Long getProductId() {
        return productId;
    }

    String getSku() {
        return sku;
    }

    String getName() {
        return name;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}
