package src.main.inventory;

import java.util.Map;
import java.time.Instant;
import java.util.HashMap;

/*
Warehouse class should accomplish the following:
- class instance should store its own name and stock level
- Read operations: name, stock level (one or all depends on my decision)
- Write operations: update stock level based on MovementType (RECEIVE, SHIP, ADJUST)

Storing variables:
- keep each variable private (only allow methods within class to access) and final (no re-assignment of name, but allow stock level mutation)
- include name param in constructor to set name

Read operations:
- name() -> return name
- stockCount(sku) -> pass sku to return count (can easily extend if we need to return multiple counts

Write operations:
- updateStockCount(sku, type, count):
    - if RECEIVE, warehouse receives stocks -> stock count of sku increases 
    - if SHIP, warehouses ships out stocks -> stock count of sku decreases
    - if ADJUST, warehouse adjusts stock count due to mistake/miscount or other reasons -> stock count is increased or decreased or re-set
        - due to stock movement -> count should be a delta (e.g. increase/decrease amount), not the newly adjusted value

To account for:
- tracking stock movement history -> stores the MOVEMENT of stocks -> stores the delta of count

Interpretation:
- the type should be used as the REASON behind the delta, not determine the delta
- for example: 
    -3 from stock, reason: SHIP
    4 to stock, reason: RECEIVE
    10 to stock, reason: ADJUST
    -2 from stock, reason ADJUST
- this way, the meaining of count param is consistent across all movements
*/

public class Warehouse {
    private final String name;
    private final Map<String, Integer> stockLevel = new HashMap<>();

    public Warehouse(String name) {
        assertName(name);
        this.name = name;
    }
    
    public String name() {
        return name;
    }

    private void assertName(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name: %s must be a non-null, non-blank string".formatted(name));
    }

    private void assertSKU(String sku) {
        if (sku == null || sku.isBlank()) throw new IllegalArgumentException("sku: %s must be a non-null, non-blank string".formatted(sku));
    }

    private void assertStockKey(String sku) {
        if (!stockLevel.containsKey(sku)) throw new IllegalStateException("sku: %s does not exist in this warehouse".formatted(sku));
    }

    private void assertQuantityForType(int quantity, MovementType type) {
        switch (type) {
            case RECEIVE -> {
                if (quantity <= 0) throw new IllegalArgumentException("count: %d for %s type must be a positive integer".formatted(quantity, type));
            }   
            case SHIP -> {
                if (quantity >= 0) throw new IllegalArgumentException("count: %d for %s type must be a negative integer".formatted(quantity, type));
            }
            case ADJUST -> {
                if (quantity == 0) throw new IllegalArgumentException("count: %d for %s type must be non-zero".formatted(quantity, type));
            }
            default -> throw new IllegalArgumentException("Unexpected type: " + type);
        } 
    }

    private int getValidSumOrThrow(int currQty, int quantity) {
        int sum;
        try {
            sum = Math.addExact(currQty, quantity);
        } catch (ArithmeticException e) {
            throw new IllegalStateException("The sum of currQty: %d and quantity: %d must not exceed the max integer value".formatted(currQty, quantity), e);
        }
        if (sum < 0) throw new IllegalStateException("quantity: %d must not take away more than currQty: %d".formatted(quantity, currQty));
        return sum;
    }

    public int stockCount(String sku) {
        assertSKU(sku);
        assertStockKey(sku);
        return stockLevel.get(sku);
    }

    // Method for adding new stock
    // If a count is added on initialization, we can't track this addition via stock movement
    // Even if we can add it here, it's better to add it as as part of update stock to keep methods pure
    public void addNewStock(String sku) {
        assertSKU(sku);
        if (stockLevel.containsKey(sku)) throw new IllegalArgumentException("sku: %s already exists in this warehouse".formatted(sku));
        stockLevel.put(sku, 0);
    }

    public StockMovement updateStock(String sku, int quantity, MovementType type) {
        assertSKU(sku);
        assertStockKey(sku);
        assertQuantityForType(quantity, type);
        int currQty = stockLevel.get(sku);
        stockLevel.replace(sku, getValidSumOrThrow(currQty, quantity));
        Instant at = Instant.now();
        return new StockMovement(sku, quantity, type, at);
    }
}
