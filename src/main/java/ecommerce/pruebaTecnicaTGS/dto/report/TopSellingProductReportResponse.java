package ecommerce.pruebaTecnicaTGS.dto.report;

import java.math.BigDecimal;

public record TopSellingProductReportResponse(
        Long productId,
        String productName,
        String brand,
        Long unitsSold,
        BigDecimal salesRevenue
) {
}
