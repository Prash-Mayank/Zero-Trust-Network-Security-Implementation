package edu.galgotias.zerotrust.policy.model;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

public record DecisionRequest(
        @NotBlank String subject,
        List<String> roles,
        @NotBlank String method,
        @NotBlank String path,
        String ip) {
}
