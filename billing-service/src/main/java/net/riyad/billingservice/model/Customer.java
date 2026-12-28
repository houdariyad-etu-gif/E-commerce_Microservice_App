package net.riyad.billingservice.model;

import lombok.*;

// Cette classe n'est pas une entite JPA : elle contient les informations
// du client recuperees depuis customer-service via Open Feign.
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Customer {
    private Long id;
    private String name;
    private String email;
}
