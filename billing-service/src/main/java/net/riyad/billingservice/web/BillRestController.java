package net.riyad.billingservice.web;

import net.riyad.billingservice.entities.Bill;
import net.riyad.billingservice.feign.CustomerRestClient;
import net.riyad.billingservice.feign.InventoryServiceRestClient;
import net.riyad.billingservice.repository.BillRepository;
import net.riyad.billingservice.repository.ProductItemRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class BillRestController {

    private final BillRepository billRepository;
    private final ProductItemRepository productItemRepository;
    private final CustomerRestClient customerRestClient;
    private final InventoryServiceRestClient inventoryServiceRestClient;

    public BillRestController(BillRepository billRepository,
                              ProductItemRepository productItemRepository,
                              CustomerRestClient customerRestClient,
                              InventoryServiceRestClient inventoryServiceRestClient) {
        this.billRepository = billRepository;
        this.productItemRepository = productItemRepository;
        this.customerRestClient = customerRestClient;
        this.inventoryServiceRestClient = inventoryServiceRestClient;
    }

    // Retourne une facture complete :
    // - Bill et ProductItem : Spring Data JPA (base billing)
    // - Customer : Open Feign vers customer-service
    // - Product : Open Feign vers inventory-service
    @GetMapping("/bills/{id}")
    public Bill getBillById(@PathVariable Long id) {
        Bill bill = billRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Bill not found : " + id));
        bill.setCustomer(customerRestClient.getCustomerById(bill.getCustomerId()));
        bill.getProductItems().forEach(productItem ->
                productItem.setProduct(inventoryServiceRestClient.getProductById(productItem.getProductId()))
        );
        return bill;
    }
}
