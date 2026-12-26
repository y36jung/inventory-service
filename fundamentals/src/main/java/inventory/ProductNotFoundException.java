package inventory;

public class ProductNotFoundException extends IllegalStateException {
    
    public ProductNotFoundException(String message) {
        super(message);
    }
}
