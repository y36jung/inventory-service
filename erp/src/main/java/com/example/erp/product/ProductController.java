package com.example.erp.product;

import com.example.erp.common.UserId;
import com.example.erp.stock.StockResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/products")
class ProductController {

    private final ProductService productService;

    ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ProductResponse create(@RequestHeader(name = UserId.HEADER, required = false) String userId,
                           @RequestBody CreateProductRequest request) {
        return productService.create(request, UserId.require(userId));
    }

    @PutMapping("/{productId}")
    ProductResponse rename(@RequestHeader(name = UserId.HEADER, required = false) String userId,
                           @PathVariable long productId,
                           @RequestBody UpdateProductRequest request) {
        UserId.require(userId);
        return productService.rename(productId, request);
    }

    @GetMapping("/by-sku/{sku}/stock")
    StockResponse seeStock(@PathVariable String sku) {
        return productService.seeStock(sku);
    }
}
