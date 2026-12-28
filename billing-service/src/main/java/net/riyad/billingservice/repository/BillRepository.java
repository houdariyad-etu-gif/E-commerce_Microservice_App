package net.riyad.billingservice.repository;

import net.riyad.billingservice.entities.Bill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

// genere un web service REST automatiquement : /bills
@RepositoryRestResource
public interface BillRepository extends JpaRepository<Bill, Long> {
}
