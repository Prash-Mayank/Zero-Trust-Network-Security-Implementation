package edu.galgotias.zerotrust.policy.repo;

import edu.galgotias.zerotrust.policy.model.AuditEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {

    List<AuditEvent> findTop100ByOrderByIdDesc();

    List<AuditEvent> findTop100ByAllowedOrderByIdDesc(boolean allowed);
}
