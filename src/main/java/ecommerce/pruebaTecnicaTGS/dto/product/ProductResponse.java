package ecommerce.pruebaTecnicaTGS.dto.product;

import java.math.BigDecimal;

public record ProductResponse(
        Long id,
        String name,
        Long categoryId,
        String categoryName,
        String brand,
        String description,
        BigDecimal price,
        long availableStock,
        boolean active
) {
}
