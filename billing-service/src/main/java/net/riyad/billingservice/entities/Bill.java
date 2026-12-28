package net.riyad.billingservice.entities;

import jakarta.persistence.*;
import lombok.*;
import net.riyad.billingservice.model.Customer;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Bill {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Date billingDate;
    // Cle etrangere vers la table customers geree par customer-service.
    private Long customerId;
    // Une facture contient plusieurs lignes (ProductItem).
    @OneToMany(mappedBy = "bill", fetch = FetchType.EAGER)
    @Builder.Default
    private List<ProductItem> productItems = new ArrayList<>();
    // @Transient : attribut non represente dans la base de donnees.
    // Il est charge par Open Feign depuis customer-service.
    @Transient
    private Customer customer;
}
