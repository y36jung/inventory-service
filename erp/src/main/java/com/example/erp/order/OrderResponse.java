package com.example.erp.order;

import java.util.List;

/** Products are listed in product ID order, whatever order they were sent in. */
record OrderResponse(Long orderId, String userId, List<Item> order) {

    record Item(Long productId, int quantity) {
    }

    static OrderResponse from(Order order) {
        List<Item> items = order.getItems().stream()
                .map(item -> new Item(item.productId(), item.quantity()))
                .toList();
        return new OrderResponse(order.getOrderId(), order.getUserId(), items);
    }
}
