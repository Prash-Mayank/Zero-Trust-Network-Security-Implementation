package edu.galgotias.zerotrust.gateway.ratelimit;

import java.net.InetSocketAddress;
import org.springframework.web.server.ServerWebExchange;

public final class ClientIp {

    private ClientIp() {
    }

    public static String of(ServerWebExchange exchange) {
        InetSocketAddress address = exchange.getRequest().getRemoteAddress();
        if (address == null || address.getAddress() == null) {
            return "unknown";
        }
        return address.getAddress().getHostAddress();
    }
}
