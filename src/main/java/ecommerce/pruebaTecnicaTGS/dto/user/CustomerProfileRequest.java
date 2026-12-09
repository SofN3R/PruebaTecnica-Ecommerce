package ecommerce.pruebaTecnicaTGS.dto.user;

import jakarta.validation.constraints.Size;

public record CustomerProfileRequest(
        @Size(max = 120) String city,
        @Size(max = 255) String address
) {
}
