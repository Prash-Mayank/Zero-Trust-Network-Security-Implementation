package edu.galgotias.zerotrust.policy.repo;

import edu.galgotias.zerotrust.policy.model.PolicyRule;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PolicyRuleRepository extends JpaRepository<PolicyRule, Long> {
}
