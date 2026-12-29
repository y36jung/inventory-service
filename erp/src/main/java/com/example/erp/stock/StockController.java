package com.example.erp.stock;

import com.example.erp.common.UserId;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/products/{productId}")
class StockController {

    private final StockService stockService;

    StockController(StockService stockService) {
        this.stockService = stockService;
    }

    @GetMapping("/stock")
    StockResponse see(@PathVariable long productId) {
        return stockService.see(productId);
    }

    @GetMapping("/stock-history")
    StockHistoryResponse seeHistory(@PathVariable long productId,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "50") int size) {
        return stockService.seeHistory(productId, page, size);
    }

    @PostMapping("/receipts")
    StockResponse receive(@RequestHeader(name = UserId.HEADER, required = false) String userId,
                          @PathVariable long productId,
                          @RequestBody ReceiveStockRequest request) {
        return stockService.receive(productId, request, UserId.require(userId));
    }

    @PostMapping("/corrections")
    StockResponse correct(@RequestHeader(name = UserId.HEADER, required = false) String userId,
                          @PathVariable long productId,
                          @RequestBody CorrectStockRequest request) {
        return stockService.correct(productId, request, UserId.require(userId));
    }
}
