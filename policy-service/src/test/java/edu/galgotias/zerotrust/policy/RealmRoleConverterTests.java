package edu.galgotias.zerotrust.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.galgotias.zerotrust.policy.config.RealmRoleConverter;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class RealmRoleConverterTests {

    private Jwt tokenWith(Map<String, Object> claims) {
        Jwt.Builder builder = Jwt.withTokenValue("t")
                .header("alg", "none")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60));
        claims.forEach(builder::claim);
        return builder.build();
    }

    @Test
    void mapsRealmRolesToAuthorities() {
        Jwt jwt = tokenWith(Map.of("realm_access", Map.of("roles", List.of("AUDITOR"))));
        var authorities = new RealmRoleConverter().convert(jwt);
        assertEquals(1, authorities.size());
        assertTrue(authorities.stream().anyMatch(a -> a.getAuthority().equals("ROLE_AUDITOR")));
    }

    @Test
    void missingRealmAccessGivesNoAuthorities() {
        assertTrue(new RealmRoleConverter().convert(tokenWith(Map.of("sub", "x"))).isEmpty());
    }
}
