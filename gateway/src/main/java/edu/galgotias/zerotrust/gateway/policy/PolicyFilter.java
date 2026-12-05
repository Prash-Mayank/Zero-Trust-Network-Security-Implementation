package edu.galgotias.zerotrust.gateway.policy;

import edu.galgotias.zerotrust.gateway.ratelimit.ClientIp;
import java.security.Principal;
import java.util.List;
import java.util.Optional;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class PolicyFilter implements GlobalFilter, Ordered {

    private final PolicyClient client;

    public PolicyFilter(PolicyClient client) {
        this.client = client;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return exchange.<Principal>getPrincipal()
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .flatMap(principal -> {
                    if (principal.isEmpty()) {
                        return chain.filter(exchange);
                    }
                    PolicyRequest request = toRequest(exchange, principal.get());
                    return client.decide(request).flatMap(decision -> {
                        if (decision.allowed()) {
                            return chain.filter(exchange);
                        }
                        exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
                        return exchange.getResponse().setComplete();
                    });
                });
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }

    private PolicyRequest toRequest(ServerWebExchange exchange, Principal principal) {
        List<String> roles = List.of();
        String subject = principal.getName();
        if (principal instanceof Authentication authentication) {
            roles = authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .filter(authority -> authority.startsWith("ROLE_"))
                    .map(authority -> authority.substring("ROLE_".length()))
                    .toList();
        }
        if (principal instanceof JwtAuthenticationToken jwt) {
            String username = jwt.getToken().getClaimAsString("preferred_username");
            if (username != null) {
                subject = username;
            }
        }
        String method = exchange.getRequest().getMethod().name();
        String path = exchange.getRequest().getPath().value();
        return new PolicyRequest(subject, roles, method, path, ClientIp.of(exchange));
    }
}
