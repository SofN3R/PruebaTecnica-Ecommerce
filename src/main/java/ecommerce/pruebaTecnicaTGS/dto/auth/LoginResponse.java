package ecommerce.pruebaTecnicaTGS.dto.auth;

import ecommerce.pruebaTecnicaTGS.model.UserRole;

public record LoginResponse(
        Long userId,
        String email,
        String numberIdentification,
        String firstName,
        String lastName,
        UserRole role
) {
}
