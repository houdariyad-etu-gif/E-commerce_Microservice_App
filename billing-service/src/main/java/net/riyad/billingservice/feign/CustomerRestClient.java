package net.riyad.billingservice.feign;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import net.riyad.billingservice.model.Customer;
import net.riyad.billingservice.model.CustomerCollection;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

// Client REST declaratif vers customer-service (resolu par Eureka).
@FeignClient(name = "customer-service")
public interface CustomerRestClient {

    @GetMapping("/customers/{id}")
    @CircuitBreaker(name = "customer-service", fallbackMethod = "getDefaultCustomer")
    Customer getCustomerById(@PathVariable("id") Long id);

    @GetMapping("/customers")
    CustomerCollection getAllCustomers();

    // Methode de repli (fallback) : appelee quand customer-service est indisponible.
    default Customer getDefaultCustomer(Long id, Exception exception) {
        exception.printStackTrace();
        return Customer.builder()
                .id(id)
                .name("Default Customer")
                .email("default@gmail.com")
                .build();
    }
}
