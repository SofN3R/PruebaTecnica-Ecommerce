package ecommerce.pruebaTecnicaTGS.dto.user;

import ecommerce.pruebaTecnicaTGS.model.UserRole;
import ecommerce.pruebaTecnicaTGS.model.UserStatus;

import java.time.LocalDateTime;

public record UserResponse(
        Long id,
        String numberIdentification,
        String firstName,
        String lastName,
        String phoneNumber,
        String email,
        UserStatus status,
        UserRole role,
        CustomerProfileResponse customerProfile,
        EmployeeProfileResponse employeeProfile,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
