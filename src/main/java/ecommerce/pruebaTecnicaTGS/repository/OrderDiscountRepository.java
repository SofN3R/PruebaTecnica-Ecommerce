package ecommerce.pruebaTecnicaTGS.repository;

import ecommerce.pruebaTecnicaTGS.model.OrderDiscount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrderDiscountRepository extends JpaRepository<OrderDiscount, Long> {

    Optional<OrderDiscount> findByOrder_Id(Long orderId);
}
