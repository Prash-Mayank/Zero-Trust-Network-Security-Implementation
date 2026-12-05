package edu.galgotias.zerotrust.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import edu.galgotias.zerotrust.gateway.policy.PolicyClient;
import edu.galgotias.zerotrust.gateway.policy.PolicyDecision;
import edu.galgotias.zerotrust.gateway.policy.PolicyRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@SpringBootTest(properties = "SERVICE_1_URI=http://localhost:1")
class PolicyFilterTests {

    @Autowired
    private ApplicationContext context;

    @MockBean
    private PolicyClient policyClient;

    private WebTestClient client;

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToApplicationContext(context)
                .apply(springSecurity())
                .configureClient()
                .build();
    }

    private WebTestClient asUser() {
        return client.mutateWith(mockJwt()
                .jwt(token -> token.claim("preferred_username", "alice"))
                .authorities(new SimpleGrantedAuthority("ROLE_USER")));
    }

    @Test
    void deniedByPolicyGives403() {
        given(policyClient.decide(any())).willReturn(Mono.just(new PolicyDecision(false, "no matching rule")));
        asUser().get().uri("/service-1/api/records").exchange().expectStatus().isForbidden();
    }

    @Test
    void allowedByPolicyPassesTheFilter() {
        given(policyClient.decide(any())).willReturn(Mono.just(new PolicyDecision(true, "allowed by rule 1")));
        asUser().get().uri("/service-1/api/records").exchange()
                .expectStatus().value(status -> assertTrue(status != 401 && status != 403,
                        "expected the request to pass the policy filter but got " + status));
    }

    @Test
    void policyServiceDownMeansDeniedBecauseTheClientFailsClosed() {
        given(policyClient.decide(any())).willReturn(Mono.just(new PolicyDecision(false, "policy service unavailable")));
        asUser().get().uri("/service-1/api/records").exchange().expectStatus().isForbidden();
    }

    @Test
    void policyReceivesSubjectRolesMethodAndPath() {
        given(policyClient.decide(any())).willReturn(Mono.just(new PolicyDecision(true, "ok")));
        asUser().get().uri("/service-1/api/records").exchange();
        ArgumentCaptor<PolicyRequest> captor = ArgumentCaptor.forClass(PolicyRequest.class);
        verify(policyClient).decide(captor.capture());
        PolicyRequest request = captor.getValue();
        assertEquals("alice", request.subject());
        assertEquals("GET", request.method());
        assertEquals("/service-1/api/records", request.path());
        assertTrue(request.roles().contains("USER"));
    }

    @Test
    void requestsWithoutTokenNeverReachThePolicyService() {
        client.get().uri("/service-1/api/records").exchange().expectStatus().isUnauthorized();
        verify(policyClient, never()).decide(any());
    }

    @Test
    void requestsDeniedBySecurityNeverReachThePolicyService() {
        client.mutateWith(mockJwt()).get().uri("/service-1/api/records").exchange().expectStatus().isForbidden();
        verify(policyClient, never()).decide(any());
    }
}
