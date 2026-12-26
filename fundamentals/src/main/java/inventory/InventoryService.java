package inventory;

import java.util.List;
import java.util.Optional;

public interface InventoryService {
    void addProduct(Product product);
    int getStockLevel(String sku);
    List<StockMovement> getHistory(String sku);
    Optional<Product> getProduct(String sku);
    StockMovement shipStock(String sku, int quantity);
    StockMovement receiveStock(String sku, int quantity);
}
