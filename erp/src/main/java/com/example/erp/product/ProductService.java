package com.example.erp.product;

import com.example.erp.common.ApiException;
import com.example.erp.common.ErrorCode;
import com.example.erp.stock.StockResponse;
import com.example.erp.stock.StockService;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ProductService {

    private static final String UNIQUE_SKU_RULE = "products_sku_key";

    private final ProductRepository products;
    private final StockService stockService;

    ProductService(ProductRepository products, StockService stockService) {
        this.products = products;
        this.stockService = stockService;
    }

    /** Saves the product, its stock row and its first history entry, or none of them. */
    @Transactional
    public ProductResponse create(CreateProductRequest request, String userId) {
        String sku = ProductRules.checkSku(request.sku());
        String name = ProductRules.checkName(request.name());

        Product product = insert(new Product(sku, name));
        stockService.startAtZero(product.getProductId(), userId);
        return ProductResponse.from(product);
    }

    /** If two people rename a product at the same time, the last save wins. */
    @Transactional
    public ProductResponse rename(long productId, UpdateProductRequest request) {
        String name = ProductRules.checkName(request.name());

        Product product = products.findById(productId).orElseThrow(ProductService::productNotFound);
        product.rename(name);
        return ProductResponse.from(products.save(product));
    }

    /** Finds the product by SKU, then uses the same code as seeing stock by ID. */
    @Transactional(readOnly = true)
    public StockResponse seeStock(String sku) {
        Product product = ProductRules.normalizeSku(sku)
                .flatMap(products::findBySku)
                .orElseThrow(ProductService::productNotFound);
        return stockService.see(product.getProductId());
    }

    private static ApiException productNotFound() {
        return new ApiException(ErrorCode.PRODUCT_NOT_FOUND, "This product doesn't exist.");
    }

    /**
     * Lets the database decide whether the SKU is taken. Looking first and then inserting would let
     * two simultaneous requests both see "not taken".
     */
    private Product insert(Product product) {
        try {
            return products.saveAndFlush(product);
        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation
                    && UNIQUE_SKU_RULE.equals(violation.getConstraintName())) {
                throw new ApiException(ErrorCode.SKU_ALREADY_EXISTS, "A product with this SKU already exists.", "sku");
            }
            throw exception;
        }
    }
}
