package edu.galgotias.zerotrust.policy.service;

import edu.galgotias.zerotrust.policy.model.DecisionRequest;
import edu.galgotias.zerotrust.policy.model.DecisionResponse;
import edu.galgotias.zerotrust.policy.model.PolicyRule;
import edu.galgotias.zerotrust.policy.repo.PolicyRuleRepository;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.util.AntPathMatcher;

@Service
public class PolicyEngine {

    private final PolicyRuleRepository rules;
    private final AntPathMatcher matcher = new AntPathMatcher();

    public PolicyEngine(PolicyRuleRepository rules) {
        this.rules = rules;
    }

    public DecisionResponse decide(DecisionRequest request, Instant now) {
        List<String> roles = request.roles() == null ? List.of() : request.roles();
        int hour = now.atZone(ZoneOffset.UTC).getHour();
        String reason = "no matching rule";
        for (PolicyRule rule : rules.findAll()) {
            if (!roles.contains(rule.getRole())) {
                continue;
            }
            if (!methodMatches(rule, request.method())) {
                continue;
            }
            if (!matcher.match(rule.getPathPattern(), request.path())) {
                continue;
            }
            if (hour < rule.getStartHour() || hour >= rule.getEndHour()) {
                reason = "outside allowed hours";
                continue;
            }
            if (!ipMatches(rule, request.ip())) {
                reason = "ip not allowed";
                continue;
            }
            return new DecisionResponse(true, "allowed by rule " + rule.getId());
        }
        return new DecisionResponse(false, reason);
    }

    private boolean methodMatches(PolicyRule rule, String method) {
        return rule.getMethod().equals("*") || rule.getMethod().equalsIgnoreCase(method);
    }

    private boolean ipMatches(PolicyRule rule, String ip) {
        String prefix = rule.getIpPrefix();
        if (prefix == null || prefix.isBlank()) {
            return true;
        }
        return ip != null && ip.startsWith(prefix);
    }
}
