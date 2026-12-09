package ecommerce.pruebaTecnicaTGS.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import ecommerce.pruebaTecnicaTGS.dto.audit.AuditLogResponse;
import ecommerce.pruebaTecnicaTGS.model.AuditLog;
import ecommerce.pruebaTecnicaTGS.model.User;
import ecommerce.pruebaTecnicaTGS.repository.AuditLogRepository;
import ecommerce.pruebaTecnicaTGS.repository.UserRepository;
import ecommerce.pruebaTecnicaTGS.security.AuthenticatedUserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public AuditLogService(
            AuditLogRepository auditLogRepository,
            UserRepository userRepository,
            ObjectMapper objectMapper
    ) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void record(
            AuthenticatedUserDetails authenticatedUser,
            String action,
            String entityName,
            Long entityId,
            Object details
    ) {
        User user = authenticatedUser == null
                ? null
                : userRepository.findById(authenticatedUser.getUserId()).orElse(null);
        JsonNode detailsJson = details == null ? null : objectMapper.valueToTree(details);
        auditLogRepository.save(new AuditLog(user, action, entityName, entityId, detailsJson));
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> findAll(
            Long userId,
            String action,
            String entityName,
            LocalDateTime startDate,
            LocalDateTime endDate
    ) {
        return auditLogRepository.search(
                        userId, normalize(action), normalize(entityName), startDate, endDate
                ).stream()
                .map(this::toResponse)
                .toList();
    }

    private AuditLogResponse toResponse(AuditLog auditLog) {
        User user = auditLog.getUser();
        String userName = user == null ? null : user.getFirstName() + " " + user.getLastName();
        return new AuditLogResponse(
                auditLog.getId(),
                user == null ? null : user.getId(),
                userName,
                user == null ? null : user.getEmail(),
                auditLog.getAction(),
                auditLog.getEntityName(),
                auditLog.getEntityId(),
                auditLog.getCreatedAt(),
                auditLog.getDetails()
        );
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
