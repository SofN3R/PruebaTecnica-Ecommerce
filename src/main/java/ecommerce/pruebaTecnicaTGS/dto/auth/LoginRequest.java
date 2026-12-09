package ecommerce.pruebaTecnicaTGS.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 190) String username,
        @NotBlank @Size(max = 72) String password
) {
}
