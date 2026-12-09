package ecommerce.pruebaTecnicaTGS.repository;

import ecommerce.pruebaTecnicaTGS.model.CustomerOrder;
import ecommerce.pruebaTecnicaTGS.model.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    @Query("""
            select distinct o
            from CustomerOrder o
            join fetch o.user
            left join fetch o.items i
            left join fetch i.variant v
            left join fetch v.product
            left join fetch o.discount
            where (:userId is null or o.user.id = :userId)
              and (:status is null or o.status = :status)
            order by o.id
            """)
    List<CustomerOrder> search(@Param("userId") Long userId, @Param("status") OrderStatus status);

    @Query("""
            select distinct o
            from CustomerOrder o
            join fetch o.user
            left join fetch o.items i
            left join fetch i.variant v
            left join fetch v.product
            left join fetch o.discount
            where o.id = :id
            """)
    Optional<CustomerOrder> findDetailedById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.id = :id")
    Optional<CustomerOrder> findByIdForUpdate(@Param("id") Long id);

    long countByUser_IdAndStatusAndCreateDateGreaterThanEqualAndCreateDateLessThanEqual(
            Long userId,
            OrderStatus status,
            LocalDateTime start,
            LocalDateTime end
    );

    boolean existsByUser_Id(Long userId);
}
