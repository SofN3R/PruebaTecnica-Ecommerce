package ecommerce.pruebaTecnicaTGS.repository;

import ecommerce.pruebaTecnicaTGS.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("""
            select log from AuditLog log
            left join fetch log.user actor
            where (:userId is null or actor.id = :userId)
              and (:action is null or lower(log.action) = lower(:action))
              and (:entityName is null or lower(log.entityName) = lower(:entityName))
              and (:startDate is null or log.createdAt >= :startDate)
              and (:endDate is null or log.createdAt <= :endDate)
            order by log.createdAt desc
            """)
    List<AuditLog> search(
            @Param("userId") Long userId,
            @Param("action") String action,
            @Param("entityName") String entityName,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );
}
