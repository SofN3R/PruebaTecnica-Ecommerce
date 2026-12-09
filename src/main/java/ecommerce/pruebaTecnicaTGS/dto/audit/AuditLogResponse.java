package ecommerce.pruebaTecnicaTGS.dto.audit;

import tools.jackson.databind.JsonNode;

import java.time.LocalDateTime;

public record AuditLogResponse(
        Long id,
        Long userId,
        String userName,
        String userEmail,
        String action,
        String entityName,
        Long entityId,
        LocalDateTime createdAt,
        JsonNode details
) {
}
