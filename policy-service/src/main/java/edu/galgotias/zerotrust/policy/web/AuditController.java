package edu.galgotias.zerotrust.policy.web;

import edu.galgotias.zerotrust.policy.model.AuditEvent;
import edu.galgotias.zerotrust.policy.repo.AuditEventRepository;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuditController {

    private final AuditEventRepository audit;

    public AuditController(AuditEventRepository audit) {
        this.audit = audit;
    }

    @GetMapping("/audit")
    public List<AuditEvent> list(@RequestParam(required = false) Boolean allowed) {
        if (allowed == null) {
            return audit.findTop100ByOrderByIdDesc();
        }
        return audit.findTop100ByAllowedOrderByIdDesc(allowed);
    }
}
