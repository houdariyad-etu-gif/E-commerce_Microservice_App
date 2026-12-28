package net.riyad.billingservice.repository;

import net.riyad.billingservice.entities.ProductItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import java.util.List;

@RepositoryRestResource
public interface ProductItemRepository extends JpaRepository<ProductItem, Long> {
    // Retourne les lignes (product items) d'une facture.
    List<ProductItem> findByBillId(Long billId);
}
