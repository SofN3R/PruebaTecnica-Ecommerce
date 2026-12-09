package ecommerce.pruebaTecnicaTGS.repository;

import ecommerce.pruebaTecnicaTGS.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByUser_Id(Long userId);

    boolean existsByUser_Id(Long userId);

    long deleteByUser_Id(Long userId);
}
