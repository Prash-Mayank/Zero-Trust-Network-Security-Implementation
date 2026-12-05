package edu.galgotias.zerotrust.gateway.policy;

import java.util.List;

public record PolicyRequest(String subject, List<String> roles, String method, String path, String ip) {
}
