package edu.galgotias.zerotrust.policy.service;

import edu.galgotias.zerotrust.policy.model.PolicyRule;
import edu.galgotias.zerotrust.policy.repo.PolicyRuleRepository;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class RuleSeeder implements CommandLineRunner {

    private final PolicyRuleRepository rules;

    public RuleSeeder(PolicyRuleRepository rules) {
        this.rules = rules;
    }

    @Override
    public void run(String... args) {
        if (rules.count() > 0) {
            return;
        }
        rules.saveAll(List.of(
                new PolicyRule("USER", "GET", "/service-1/api/records/**", 0, 24, null),
                new PolicyRule("USER", "POST", "/service-1/api/records", 0, 24, null),
                new PolicyRule("ADMIN", "*", "/service-1/api/**", 0, 24, null),
                new PolicyRule("AUDITOR", "GET", "/service-1/api/**", 0, 24, null),
                new PolicyRule("ADMIN", "GET", "/policy/audit", 0, 24, null),
                new PolicyRule("AUDITOR", "GET", "/policy/audit", 0, 24, null)));
    }
}
