package ecommerce.pruebaTecnicaTGS.repository;

import ecommerce.pruebaTecnicaTGS.model.Inventory;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    Optional<Inventory> findByVariant_Id(Long variantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select i
            from Inventory i
            join fetch i.variant v
            join fetch v.product
            where v.id in :variantIds
            order by i.id
            """)
    List<Inventory> findByVariantIdsForUpdate(@Param("variantIds") List<Long> variantIds);

    @Query(value = """
            SELECT id_variant
            FROM inventory
            WHERE stock > 0
            ORDER BY RAND()
            LIMIT 4
            FOR UPDATE
            """, nativeQuery = true)
    List<Long> findFourRandomAvailableVariantIdsForUpdate();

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
