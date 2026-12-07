package edu.galgotias.zerotrust.gateway.policy;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Component
public class PolicyClient {

    private static final Logger log = LoggerFactory.getLogger(PolicyClient.class);

    private final WebClient webClient;
    private final String internalKey;

    public PolicyClient(
            WebClient.Builder builder,
            @Value("${policy.url:http://localhost:8083}") String url,
            @Value("${policy.internal-key:change-me-internal-key}") String internalKey) {
        this.webClient = builder.baseUrl(url).build();
        this.internalKey = internalKey;
    }

    public Mono<PolicyDecision> decide(PolicyRequest request) {
        return webClient.post()
                .uri("/internal/decide")
                .header("X-Internal-Key", internalKey)
                .bodyValue(request)
                .retrieve()
                .bodyToMono(PolicyDecision.class)
                .timeout(Duration.ofSeconds(2))
                .onErrorResume(error -> {
                    log.warn("policy decision failed, denying request: {}", error.toString());
                    return Mono.just(new PolicyDecision(false, "policy service unavailable"));
                });
    }
}
