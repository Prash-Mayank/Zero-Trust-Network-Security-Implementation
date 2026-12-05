package edu.galgotias.zerotrust.gateway.policy;

public record PolicyDecision(boolean allowed, String reason) {
}
