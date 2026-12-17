package src.main.inventory;

import java.time.Instant;

public record StockMovement(String sku, int quantity, MovementType type, Instant at) { }
