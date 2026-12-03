package edu.galgotias.zerotrust.service1.controller;

import edu.galgotias.zerotrust.service1.model.CreateRecordRequest;
import edu.galgotias.zerotrust.service1.model.RecordItem;
import edu.galgotias.zerotrust.service1.store.RecordStore;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class RecordController {

    private final RecordStore store;

    public RecordController(RecordStore store) {
        this.store = store;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "up");
    }

    @GetMapping("/records")
    public List<RecordItem> list(Authentication authentication, @AuthenticationPrincipal Jwt jwt) {
        if (canSeeAll(authentication)) {
            return store.all();
        }
        return store.ownedBy(username(jwt));
    }

    @GetMapping("/records/{id}")
    public RecordItem get(@PathVariable long id, Authentication authentication, @AuthenticationPrincipal Jwt jwt) {
        RecordItem item = store.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!canSeeAll(authentication) && !item.owner().equals(username(jwt))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return item;
    }

    @PostMapping("/records")
    @ResponseStatus(HttpStatus.CREATED)
    public RecordItem create(@Valid @RequestBody CreateRecordRequest request, @AuthenticationPrincipal Jwt jwt) {
        return store.add(username(jwt), request.text());
    }

    @DeleteMapping("/records/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        if (!store.remove(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private boolean canSeeAll(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_AUDITOR"));
    }

    private String username(Jwt jwt) {
        String name = jwt.getClaimAsString("preferred_username");
        return name != null ? name : jwt.getSubject();
    }
}
