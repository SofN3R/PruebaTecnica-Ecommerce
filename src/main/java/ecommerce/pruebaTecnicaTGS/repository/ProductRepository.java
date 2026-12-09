package ecommerce.pruebaTecnicaTGS.repository;

import ecommerce.pruebaTecnicaTGS.dto.report.ActiveProductReportResponse;
import ecommerce.pruebaTecnicaTGS.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsByCategory_Id(Long categoryId);

    @Query("""
            select p
            from Product p
            join fetch p.category c
            where (:name is null or lower(p.name) like lower(concat('%', :name, '%')))
              and (:brand is null or lower(p.brand) like lower(concat('%', :brand, '%')))
              and (:categoryId is null or c.id = :categoryId)
            order by p.id
            """)
    List<Product> search(
            @Param("name") String name,
            @Param("brand") String brand,
            @Param("categoryId") Long categoryId
    );

    @Query("select p from Product p join fetch p.category where p.id = :id")
    Optional<Product> findDetailedById(@Param("id") Long id);

    @Query("""
            select new ecommerce.pruebaTecnicaTGS.dto.report.ActiveProductReportResponse(
                p.id, p.name, p.brand, p.price, c.id, c.name, sum(i.stock)
            )
            from Product p
            join p.category c
            join p.variants v
            join v.inventory i
            where i.stock > 0
            group by p.id, p.name, p.brand, p.price, c.id, c.name
            order by p.name, p.id
            """)
    List<ActiveProductReportResponse> findActiveProductsReport();
}
