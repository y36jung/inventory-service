package com.example.erp.stock;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.repository.Repository;

import java.util.Optional;

/** Add-only, so it offers no way to delete. JpaRepository would include delete methods. */
interface StockHistoryRepository extends Repository<StockHistory, Long> {

    StockHistory save(StockHistory entry);

    Optional<StockHistory> findByRequestKey(String requestKey);

    Slice<StockHistory> findByProductIdOrderByHistoryIdDesc(long productId, Pageable page);
}
