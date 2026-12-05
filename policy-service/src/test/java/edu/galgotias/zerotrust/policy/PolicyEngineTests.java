package edu.galgotias.zerotrust.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.galgotias.zerotrust.policy.model.DecisionRequest;
import edu.galgotias.zerotrust.policy.model.DecisionResponse;
import edu.galgotias.zerotrust.policy.model.PolicyRule;
import edu.galgotias.zerotrust.policy.repo.PolicyRuleRepository;
import edu.galgotias.zerotrust.policy.service.PolicyEngine;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class PolicyEngineTests {

    private static final Instant NOON = Instant.parse("2026-01-01T12:00:00Z");

    @Autowired
    private PolicyEngine engine;

    @Autowired
    private PolicyRuleRepository rules;

    private DecisionRequest request(String role, String method, String path, String ip) {
        return new DecisionRequest("tester", List.of(role), method, path, ip);
    }

    private boolean allowed(String role, String method, String path) {
        return engine.decide(request(role, method, path, "127.0.0.1"), NOON).allowed();
    }

    @Test
    void userCanListAndReadRecords() {
        assertTrue(allowed("USER", "GET", "/service-1/api/records"));
        assertTrue(allowed("USER", "GET", "/service-1/api/records/5"));
    }

    @Test
    void userCanCreateRecords() {
        assertTrue(allowed("USER", "POST", "/service-1/api/records"));
    }

    @Test
    void userCannotDelete() {
        assertFalse(allowed("USER", "DELETE", "/service-1/api/records/5"));
    }

    @Test
    void adminCanDelete() {
        assertTrue(allowed("ADMIN", "DELETE", "/service-1/api/records/5"));
    }

    @Test
    void auditorCanReadButNotWrite() {
        assertTrue(allowed("AUDITOR", "GET", "/service-1/api/records"));
        assertFalse(allowed("AUDITOR", "POST", "/service-1/api/records"));
    }

    @Test
    void onlyAuditorAndAdminCanReadTheAuditLog() {
        assertTrue(allowed("AUDITOR", "GET", "/policy/audit"));
        assertTrue(allowed("ADMIN", "GET", "/policy/audit"));
        assertFalse(allowed("USER", "GET", "/policy/audit"));
    }

    @Test
    void unknownPathIsDeniedEvenForAdmin() {
        DecisionResponse response = engine.decide(request("ADMIN", "GET", "/other", "127.0.0.1"), NOON);
        assertFalse(response.allowed());
        assertEquals("no matching rule", response.reason());
    }

    @Test
    void noRolesMeansDenied() {
        DecisionRequest request = new DecisionRequest("tester", null, "GET", "/service-1/api/records", "127.0.0.1");
        assertFalse(engine.decide(request, NOON).allowed());
    }

    @Test
    void hourRuleAllowsInsideAndDeniesOutside() {
        rules.save(new PolicyRule("OFFICE", "GET", "/service-1/api/**", 9, 17, null));
        DecisionRequest request = request("OFFICE", "GET", "/service-1/api/records", "127.0.0.1");
        assertTrue(engine.decide(request, Instant.parse("2026-01-01T10:00:00Z")).allowed());
        DecisionResponse late = engine.decide(request, Instant.parse("2026-01-01T20:00:00Z"));
        assertFalse(late.allowed());
        assertEquals("outside allowed hours", late.reason());
    }

    @Test
    void ipRuleAllowsMatchingPrefixOnly() {
        rules.save(new PolicyRule("LAN", "GET", "/service-1/api/**", 0, 24, "10.0."));
        assertTrue(engine.decide(request("LAN", "GET", "/service-1/api/records", "10.0.0.5"), NOON).allowed());
        DecisionResponse outside = engine.decide(request("LAN", "GET", "/service-1/api/records", "8.8.8.8"), NOON);
        assertFalse(outside.allowed());
        assertEquals("ip not allowed", outside.reason());
        assertFalse(engine.decide(request("LAN", "GET", "/service-1/api/records", null), NOON).allowed());
    }
}
