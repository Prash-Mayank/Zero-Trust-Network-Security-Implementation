package edu.galgotias.zerotrust.service1;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.galgotias.zerotrust.service1.config.RealmRoleConverter;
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
        Jwt jwt = tokenWith(Map.of("realm_access", Map.of("roles", List.of("USER", "ADMIN"))));
        var authorities = new RealmRoleConverter().convert(jwt);
        assertEquals(2, authorities.size());
        assertTrue(authorities.stream().anyMatch(a -> a.getAuthority().equals("ROLE_USER")));
        assertTrue(authorities.stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
    }

    @Test
    void missingRealmAccessGivesNoAuthorities() {
        Jwt jwt = tokenWith(Map.of("sub", "x"));
        assertTrue(new RealmRoleConverter().convert(jwt).isEmpty());
    }

    @Test
    void malformedRolesGiveNoAuthorities() {
        Jwt jwt = tokenWith(Map.of("realm_access", Map.of("roles", "ADMIN")));
        assertTrue(new RealmRoleConverter().convert(jwt).isEmpty());
    }
}
