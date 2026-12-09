package ecommerce.pruebaTecnicaTGS.dto.order;

import ecommerce.pruebaTecnicaTGS.model.DiscountType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrderDiscountResponse(
        Long id,
        DiscountType discountType,
        BigDecimal discountPercentage,
        BigDecimal discountAmount,
        boolean randomOrderDiscount,
        boolean additionalDiscount,
        LocalDateTime createdAt
) {
}
