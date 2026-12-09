package ecommerce.pruebaTecnicaTGS.repository;

import ecommerce.pruebaTecnicaTGS.dto.report.FrequentCustomerReportResponse;
import ecommerce.pruebaTecnicaTGS.model.Customer;
import ecommerce.pruebaTecnicaTGS.model.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByUser_Id(Long userId);

    boolean existsByUser_Id(Long userId);

    long deleteByUser_Id(Long userId);

    @Query("""
            select new ecommerce.pruebaTecnicaTGS.dto.report.FrequentCustomerReportResponse(
                u.id,
                concat(concat(u.firstName, ' '), u.lastName),
                u.email,
                count(customerOrder.id)
            )
            from CustomerOrder customerOrder
            join customerOrder.user u
            join u.customer customerProfile
            where customerOrder.status = :status
              and customerOrder.createDate >= :start
              and customerOrder.createDate <= :end
            group by u.id, u.firstName, u.lastName, u.email
            having count(customerOrder.id) >= :minimumOrders
            order by count(customerOrder.id) desc, u.id asc
            """)
    List<FrequentCustomerReportResponse> findTopFrequentCustomers(
            @Param("status") OrderStatus status,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("minimumOrders") long minimumOrders,
            Pageable pageable
    );
}
