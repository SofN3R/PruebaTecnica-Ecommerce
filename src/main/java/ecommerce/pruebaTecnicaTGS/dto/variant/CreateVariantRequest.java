package ecommerce.pruebaTecnicaTGS.dto.variant;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CreateVariantRequest(
        @Size(max = 80)
        String type,

        @Size(max = 80)
        String color,

        @Size(max = 50)
        String size,

        @NotNull
        @PositiveOrZero
        Integer initialStock
) {
}
