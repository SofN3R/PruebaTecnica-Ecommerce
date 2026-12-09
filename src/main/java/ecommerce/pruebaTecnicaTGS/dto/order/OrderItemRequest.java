package ecommerce.pruebaTecnicaTGS.dto.order;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record OrderItemRequest(
        @NotNull @Positive Long variantId,
        @NotNull @Positive Integer quantity
) {
}
