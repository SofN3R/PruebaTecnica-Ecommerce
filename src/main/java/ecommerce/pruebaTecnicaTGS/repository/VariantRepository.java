package ecommerce.pruebaTecnicaTGS.repository;

import ecommerce.pruebaTecnicaTGS.model.Variant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VariantRepository extends JpaRepository<Variant, Long> {

    boolean existsByProduct_Id(Long productId);

    Optional<Variant> findByIdAndProduct_Id(Long variantId, Long productId);

    @Query("""
            select v.id as id,
                   v.product.id as productId,
                   v.sku as sku,
                   v.type as type,
                   v.color as color,
                   v.size as size,
                   coalesce(i.stock, 0) as stock
            from Variant v
            left join v.inventory i
            where v.product.id = :productId
            order by v.id
            """)
    List<VariantView> findVariantViewsByProductId(@Param("productId") Long productId);

    @Query(value = "SELECT COUNT(*) FROM order_item WHERE id_variant = :variantId", nativeQuery = true)
    Long countOrderItemReferences(@Param("variantId") Long variantId);

    interface VariantView {
        Long getId();

        Long getProductId();

        String getSku();

        String getType();

        String getColor();

        String getSize();

        Integer getStock();
    }
}
