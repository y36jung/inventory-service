package com.example.erp.order;

import com.example.erp.common.ApiException;
import com.example.erp.common.ErrorCode;
import com.example.erp.stock.StockRules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Checks an order before anything is locked or changed. */
final class OrderRules {

    private OrderRules() {
    }

    /** Returns the products in ascending ID order, which is the order every caller must lock them in. */
    static List<OrderItem> checkItems(List<PlaceOrderRequest.Item> requested) {
        if (requested == null || requested.isEmpty()) {
            throw invalidFormat();
        }
        List<OrderItem> items = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (PlaceOrderRequest.Item item : requested) {
            if (item == null || item.productId() == null) {
                throw invalidFormat();
            }
            if (!StockRules.isValidQuantity(item.quantity())) {
                throw new ApiException(ErrorCode.INVALID_QUANTITY,
                        "The quantity must be a whole number from 1 to 1,000,000.", "quantity", item.productId());
            }
            if (!seen.add(item.productId())) {
                throw new ApiException(ErrorCode.DUPLICATE_PRODUCT_ORDER,
                        "List each product once, with its total quantity.", "order", item.productId());
            }
            items.add(new OrderItem(item.productId(), item.quantity().intValueExact()));
        }
        items.sort(Comparator.comparing(OrderItem::productId));
        return items;
    }

    private static ApiException invalidFormat() {
        return new ApiException(ErrorCode.INVALID_ORDER_FORMAT,
                "Send a list of at least one product, each with a productId and a quantity.", "order");
    }
}
