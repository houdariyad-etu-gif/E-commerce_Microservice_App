package net.riyad.billingservice.model;

import lombok.*;

// Cette classe n'est pas une entite JPA : elle contient les informations
// du produit recuperees depuis inventory-service via Open Feign.
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Product {
    private Long id;
    private String name;
    private double price;
    private int quantity;
}
