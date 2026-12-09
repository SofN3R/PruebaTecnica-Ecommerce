package ecommerce.pruebaTecnicaTGS.repository;

import ecommerce.pruebaTecnicaTGS.dto.report.TopSellingProductReportResponse;
import ecommerce.pruebaTecnicaTGS.model.OrderItem;
import ecommerce.pruebaTecnicaTGS.model.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    List<OrderItem> findByOrder_IdOrderByIdAsc(Long orderId);

    @Query("""
            select new ecommerce.pruebaTecnicaTGS.dto.report.TopSellingProductReportResponse(
                p.id, p.name, p.brand, sum(item.quantity),
                sum(item.unitPriceAtPurchase * item.quantity)
            )
            from OrderItem item
            join item.order customerOrder
            join item.variant variant
            join variant.product p
            where customerOrder.status = :status
            group by p.id, p.name, p.brand
            order by sum(item.quantity) desc, p.name asc, p.id asc
            """)
    List<TopSellingProductReportResponse> findTopSellingProducts(
            @Param("status") OrderStatus status,
            Pageable pageable
    );
}
