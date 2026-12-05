package edu.galgotias.zerotrust.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import edu.galgotias.zerotrust.gateway.policy.PolicyClient;
import edu.galgotias.zerotrust.gateway.policy.PolicyDecision;
import edu.galgotias.zerotrust.gateway.policy.PolicyRequest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

class PolicyClientTests {

    @Test
    void unreachablePolicyServiceMeansDenied() {
        PolicyClient client = new PolicyClient(WebClient.builder(), "http://localhost:1", "key");
        PolicyRequest request = new PolicyRequest("alice", List.of("USER"), "GET", "/service-1/api/records", "127.0.0.1");
        PolicyDecision decision = client.decide(request).block();
        assertFalse(decision.allowed());
        assertEquals("policy service unavailable", decision.reason());
    }
}
