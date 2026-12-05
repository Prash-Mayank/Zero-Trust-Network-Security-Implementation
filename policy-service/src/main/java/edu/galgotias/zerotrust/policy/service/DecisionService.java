package edu.galgotias.zerotrust.policy.service;

import edu.galgotias.zerotrust.policy.model.AuditEvent;
import edu.galgotias.zerotrust.policy.model.DecisionRequest;
import edu.galgotias.zerotrust.policy.model.DecisionResponse;
import edu.galgotias.zerotrust.policy.repo.AuditEventRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class DecisionService {

    private final PolicyEngine engine;
    private final AuditEventRepository audit;

    public DecisionService(PolicyEngine engine, AuditEventRepository audit) {
        this.engine = engine;
        this.audit = audit;
    }

    public DecisionResponse decideAndAudit(DecisionRequest request, Instant now) {
        DecisionResponse decision = engine.decide(request, now);
        List<String> roles = request.roles() == null ? List.of() : request.roles();
        audit.save(new AuditEvent(
                now,
                limit(request.subject(), 255),
                limit(String.join(",", roles), 255),
                limit(request.method(), 16),
                limit(request.path(), 500),
                limit(request.ip(), 64),
                decision.allowed(),
                limit(decision.reason(), 255)));
        return decision;
    }

    private String limit(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
