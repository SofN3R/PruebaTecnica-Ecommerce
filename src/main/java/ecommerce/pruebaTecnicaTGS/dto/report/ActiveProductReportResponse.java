package ecommerce.pruebaTecnicaTGS.dto.report;

import java.math.BigDecimal;

public record ActiveProductReportResponse(
        Long productId,
        String productName,
        String brand,
        BigDecimal price,
        Long categoryId,
        String categoryName,
        Long totalStock
) {
}
