package net.riyad.billingservice.feign;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import net.riyad.billingservice.model.Product;
import net.riyad.billingservice.model.ProductCollection;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

// Client REST declaratif vers inventory-service (resolu par Eureka).
@FeignClient(name = "inventory-service")
public interface InventoryServiceRestClient {

    @GetMapping("/products/{id}")
    @CircuitBreaker(name = "inventory-service", fallbackMethod = "getDefaultProduct")
    Product getProductById(@PathVariable("id") Long id);

    @GetMapping("/products")
    ProductCollection getAllProducts();

    // Methode de repli (fallback) : appelee quand inventory-service est indisponible.
    default Product getDefaultProduct(Long id, Exception exception) {
        exception.printStackTrace();
        return Product.builder()
                .id(id)
                .price(0.0)
                .quantity(0)
                .build();
    }
}
