package net.riyad.billingservice.entities;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;
import net.riyad.billingservice.model.Product;

@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ProductItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    // Cle etrangere vers la table products geree par inventory-service.
    private Long productId;
    // Relation bidirectionnelle Bill <-> ProductItem.
    // @JsonProperty WRITE_ONLY : on ignore Bill pendant la serialisation JSON
    // pour eviter la boucle infinie.
    @ManyToOne
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private Bill bill;
    private int quantity;
    private double unitPrice;
    // @Transient : attribut non represente dans la base de donnees.
    // Il est charge par Open Feign depuis inventory-service.
    @Transient
    private Product product;
}
