package inventory;

public class InsufficientStockException extends IllegalStateException {

    public InsufficientStockException(int requestedQty, int availableQty, String sku) {
        super("Requested quantity cannot exceed the available quantity of this product. Requested Quantity: %d, Available Quantity: %d, Product sku: %s".formatted(requestedQty, availableQty, sku));
    }
    
}
