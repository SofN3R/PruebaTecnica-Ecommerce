package ecommerce.pruebaTecnicaTGS.dto.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmployeeProfileRequest(
        @NotBlank @Size(max = 120) String position,
        @Size(max = 1000) String permissions
) {
}
