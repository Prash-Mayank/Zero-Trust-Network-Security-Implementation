package edu.galgotias.zerotrust.policy.web;

import edu.galgotias.zerotrust.policy.model.DecisionRequest;
import edu.galgotias.zerotrust.policy.model.DecisionResponse;
import edu.galgotias.zerotrust.policy.service.DecisionService;
import jakarta.validation.Valid;
import java.time.Instant;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal")
public class DecisionController {

    private final DecisionService service;

    public DecisionController(DecisionService service) {
        this.service = service;
    }

    @PostMapping("/decide")
    public DecisionResponse decide(@Valid @RequestBody DecisionRequest request) {
        return service.decideAndAudit(request, Instant.now());
    }
}
