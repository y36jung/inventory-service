package com.example.erp.order;

import com.example.erp.common.RequestKey;
import com.example.erp.stock.StockService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
class OrderService {

    private final OrderRepository orders;
    private final StockService stockService;

    OrderService(OrderRepository orders, StockService stockService) {
        this.orders = orders;
        this.stockService = stockService;
    }

    /** Accepts the whole order or none of it. Stock, history and the order share this transaction. */
    @Transactional
    public OrderResponse place(PlaceOrderRequest request, String userId) {
        String requestKey = RequestKey.require(request.requestKey());
        List<OrderItem> items = OrderRules.checkItems(request.order());

        // Stops at the first product that's short, so a rejected order doesn't lock the rest.
        for (OrderItem item : items) {
            stockService.lockAndCheck(item.productId(), item.quantity());
        }

        Order order = orders.save(new Order(userId, requestKey, items));
        for (OrderItem item : items) {
            stockService.takeForOrder(item.productId(), item.quantity(), order.getOrderId(), userId);
        }
        return OrderResponse.from(order);
    }
}
