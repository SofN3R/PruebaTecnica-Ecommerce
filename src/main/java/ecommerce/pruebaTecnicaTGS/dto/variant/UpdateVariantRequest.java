package ecommerce.pruebaTecnicaTGS.dto.variant;

import jakarta.validation.constraints.Size;

public record UpdateVariantRequest(
        @Size(max = 80)
        String type,

        @Size(max = 80)
        String color,

        @Size(max = 50)
        String size
) {
}
