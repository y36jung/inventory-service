package com.example.erp.order;

import org.springframework.data.repository.Repository;

/** Add-only, like the database permissions. JpaRepository would include delete methods. */
interface OrderRepository extends Repository<Order, Long> {

    Order save(Order order);
}
