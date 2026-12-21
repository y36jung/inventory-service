package inventory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class InMemoryInventoryService implements InventoryService {
    // In-memory stores:
    private final Map<String, Product> products = new HashMap<>();
    private final Map<String, Integer> stockLevel = new HashMap<>();
    private final List<StockMovement> history = new ArrayList<>();

    private void assertStockLevelHasSKU(String sku) {
        if (!stockLevel.containsKey(sku)) throw new IllegalStateException("sku: %s does not exist in stockLevel".formatted(sku));
    }

    // WRITE OPERATIONS

    // Mutates: adds product to products map and stocklevel, using sku key
    // Params: Product product -> {String sku, String name, BigDecimal unitPrice}
    // Validation: lives in product record
    @Override
    public synchronized void addProduct(Product product) {
        Objects.requireNonNull(product, "product cannot be null");
        String sku = product.sku();

        // Check sku absence
        if (products.containsKey(sku)) throw new IllegalArgumentException("sku: %s already exists in products".formatted(sku));

        // Add new product in category, and set new stock level to 0
        products.put(sku, product);
        stockLevel.put(sku, 0);
    }

    // Returns: stockMovement object update
    // Mutates: stockLevel, history (both on success, neither on failure)
    // Validation: 
    // - sku (invalid sku, check sku existence in products)
    // - quantity (positive integer check, also check if quantity to ship is less than available
    //  - this time, stock movement type determines direction -> easier to maintain code and either way works
    //  - if this becomes a problem due to inconsistency with warehouse class, we can fix later
    @Override
    public synchronized StockMovement shipStock(String sku, int quantity) {
        // Assertions
        Validation.assertProperString(sku, "sku");
        Validation.assertQuantity(quantity);

        // Check sku existence
        assertStockLevelHasSKU(sku);
        int currentLevel = stockLevel.get(sku);
        if (currentLevel-quantity < 0) throw new IllegalStateException("quantity: %d cannot exceed the current stock level. Current stock level: %d".formatted(quantity, currentLevel));

        // Get update time and stockmovement log
        Instant now = Instant.now();
        StockMovement shipped = new StockMovement(sku, quantity, MovementType.SHIP, now);

        // Update stock level
        stockLevel.replace(sku, currentLevel-quantity);
        // Add new StockMovement history
        history.add(shipped);
        return shipped;
    }

    // Returns: stockMovement object update
    // Mutates: stockLevel, history (both on success, neither on failure)
    // Validation: 
    // - sku (invalid sku, check sku existence in products)
    // - quantity (positive integer check, check if sum of quantity and currentLevle does not exceed max int)
    @Override
    public synchronized StockMovement receiveStock(String sku, int quantity) {
        // Assertions
        Validation.assertProperString(sku, "sku");
        Validation.assertQuantity(quantity);

        // Check sku existence
        assertStockLevelHasSKU(sku);
        int currentLevel = stockLevel.get(sku);
        
        // Check that sum does not exist the max int limit
        int nextLevel;
        try {
            nextLevel = Math.addExact(currentLevel, quantity);
        } catch (ArithmeticException e) {
            throw new IllegalStateException("The sum of currentLevel: %d and quantity: %d must not exceed the max integer value".formatted(currentLevel, quantity), e);
        }

        // Get update time and stockmovement log
        Instant now = Instant.now();
        StockMovement received = new StockMovement(sku, quantity, MovementType.RECEIVE, now);

        // Update stock level
        stockLevel.replace(sku, nextLevel);
        // Add new StockMovement history
        history.add(received);
        return received;
    }


    // READ OPERATIONS

    // Returns: stock level associated with sku
    // Validation: sku (invalid sku, check sku existence in products)
    @Override
    public synchronized int getStockLevel(String sku) {
        // Assertions
        Validation.assertProperString(sku, "sku");
        assertStockLevelHasSKU(sku);
        return stockLevel.get(sku);
    }

    // Returns: list of all stockmovements related to sku, empty list if nothing
    // Validation: sku (invalid sku)
    @Override
    public synchronized List<StockMovement> getHistory(String sku) {
        // Assertions
        Validation.assertProperString(sku, "sku");
        return history.stream().filter(sm -> sku.equals(sm.sku())).toList();
    }

    // Returns: product related to sku, void if nothing found
    // Validation: sku (invalid sku)
    @Override
    public synchronized Optional<Product> getProduct(String sku) {
        // Assertions
        Validation.assertProperString(sku, "sku");
        return Optional.ofNullable(products.get(sku));
    }

}
