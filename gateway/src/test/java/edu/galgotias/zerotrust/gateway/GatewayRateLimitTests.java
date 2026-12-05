package edu.galgotias.zerotrust.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import java.util.ArrayList;
import java.util.List;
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

@SpringBootTest(properties = {
        "SERVICE_1_URI=http://localhost:1",
        "gateway.rate-limit.capacity=3",
        "gateway.rate-limit.refill-per-second=0.0001"
})
class GatewayRateLimitTests {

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

    @Test
    void requestsOverTheLimitAreRejectedWith429() {
        WebTestClient authed = client.mutateWith(mockJwt()
                .jwt(token -> token.subject("rate-user"))
                .authorities(new SimpleGrantedAuthority("ROLE_USER")));
        List<Integer> statuses = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            authed.get().uri("/service-1/api/records").exchange()
                    .expectStatus().value(statuses::add);
        }
        assertEquals(6, statuses.size());
        assertTrue(statuses.subList(0, 3).stream().noneMatch(status -> status == 429));
        assertTrue(statuses.subList(3, 6).stream().allMatch(status -> status == 429));
    }
}
