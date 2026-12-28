package net.riyad.billingservice;

import net.riyad.billingservice.entities.Bill;
import net.riyad.billingservice.entities.ProductItem;
import net.riyad.billingservice.feign.CustomerRestClient;
import net.riyad.billingservice.feign.InventoryServiceRestClient;
import net.riyad.billingservice.model.Customer;
import net.riyad.billingservice.model.Product;
import net.riyad.billingservice.repository.BillRepository;
import net.riyad.billingservice.repository.ProductItemRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;

import java.util.Collection;
import java.util.Date;
import java.util.Random;

@SpringBootApplication
// @EnableFeignClients : active Open Feign pour creer les implementations des interfaces @FeignClient
@EnableFeignClients
public class BillingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(BillingServiceApplication.class, args);
    }

    // Au demarrage : recupere les clients (customer-service) et les produits (inventory-service)
    // via Open Feign, puis cree une facture par client avec une ligne par produit.
    @Bean
    CommandLineRunner start(BillRepository billRepository,
                            ProductItemRepository productItemRepository,
                            CustomerRestClient customerRestClient,
                            InventoryServiceRestClient inventoryServiceRestClient) {
        return args -> {
            Collection<Customer> customers = customerRestClient.getAllCustomers().getContent();
            Collection<Product> products = inventoryServiceRestClient.getAllProducts().getContent();

            customers.forEach(customer -> {
                Bill bill = Bill.builder()
                        .billingDate(new Date())
                        .customerId(customer.getId())
                        .build();
                billRepository.save(bill);
                products.forEach(product -> {
                    ProductItem productItem = ProductItem.builder()
                            .bill(bill)
                            .productId(product.getId())
                            .quantity(1 + new Random().nextInt(10))
                            .unitPrice(product.getPrice())
                            .build();
                    productItemRepository.save(productItem);
                });
            });
        };
    }
}
