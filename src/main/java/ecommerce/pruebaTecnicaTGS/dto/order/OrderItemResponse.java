package ecommerce.pruebaTecnicaTGS.dto.order;

import java.math.BigDecimal;

public record OrderItemResponse(
        Long id,
        Long variantId,
        String sku,
        String productName,
        Integer quantity,
        BigDecimal unitPriceAtPurchase,
        BigDecimal lineTotal
) {
}
