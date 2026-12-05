package edu.galgotias.zerotrust.gateway;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import edu.galgotias.zerotrust.gateway.policy.PolicyClient;
import edu.galgotias.zerotrust.gateway.policy.PolicyDecision;
import org.springframework.boot.test.mock.mockito.MockBean;
import reactor.core.publisher.Mono;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(properties = "SERVICE_1_URI=http://localhost:1")
class GatewaySecurityTests {

    @Autowired
    private ApplicationContext context;

    @MockBean
    private PolicyClient policyClient;

    private WebTestClient client;

    @BeforeEach
    void setUp() {
        given(policyClient.decide(any())).willReturn(Mono.just(new PolicyDecision(true, "test")));
        client = WebTestClient.bindToApplicationContext(context)
                .apply(springSecurity())
                .configureClient()
                .build();
    }

    private void assertPassedSecurity(WebTestClient.ResponseSpec response) {
        response.expectStatus().value(status -> assertTrue(status != 401 && status != 403,
                "expected the request to pass security but got " + status));
    }

    @Test
    void noTokenIsRejected() {
        client.get().uri("/service-1/api/records").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void invalidTokenIsRejected() {
        client.get().uri("/service-1/api/records")
                .header("Authorization", "Bearer not-a-real-token")
                .exchange().expectStatus().isUnauthorized();
    }

    @Test
    void tokenWithoutKnownRoleIsForbidden() {
        client.mutateWith(mockJwt()).get().uri("/service-1/api/records")
                .exchange().expectStatus().isForbidden();
    }

    @Test
    void userRolePassesTheGateway() {
        assertPassedSecurity(client
                .mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .get().uri("/service-1/api/records").exchange());
    }

    @Test
    void auditorRolePassesTheGateway() {
        assertPassedSecurity(client
                .mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_AUDITOR")))
                .get().uri("/service-1/api/records").exchange());
    }

    @Test
    void healthIsPublic() {
        assertPassedSecurity(client.get().uri("/service-1/api/health").exchange());
    }

    @Test
    void unknownPathIsDeniedEvenForAdmin() {
        client.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .get().uri("/other").exchange().expectStatus().isForbidden();
    }

    @Test
    void pathWithoutServicePrefixIsDenied() {
        client.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .get().uri("/api/records").exchange().expectStatus().isForbidden();
    }
}
