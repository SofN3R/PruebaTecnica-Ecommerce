package ecommerce.pruebaTecnicaTGS.repository;

import ecommerce.pruebaTecnicaTGS.model.Inventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    @Query("""
            select v.product.id as productId, sum(i.stock) as availableStock
            from Inventory i
            join i.variant v
            where v.product.id in :productIds
            group by v.product.id
            """)
    List<ProductStock> sumStockByProductIds(@Param("productIds") List<Long> productIds);

    interface ProductStock {
        Long getProductId();

        Long getAvailableStock();
    }
}
