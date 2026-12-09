package ecommerce.pruebaTecnicaTGS.dto.user;

import ecommerce.pruebaTecnicaTGS.model.UserRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank @Size(max = 40) String numberIdentification,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Size(min = 8, max = 72) String password,
        @Size(max = 30) String phoneNumber,
        @NotBlank @Email @Size(max = 190) String email,
        @NotNull UserRole role,
        @Valid CustomerProfileRequest customerProfile,
        @Valid EmployeeProfileRequest employeeProfile
) {
}
