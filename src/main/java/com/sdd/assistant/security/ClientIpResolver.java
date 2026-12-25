package com.sdd.assistant.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Resolve the client IP for rate limiting. X-Forwarded-For is only trusted
 * when the direct peer is a configured trusted proxy (for example Caddy).
 */
@Component
public class ClientIpResolver {
    private static final Pattern IP_LITERAL = Pattern.compile("[0-9a-fA-F:.]+");
    private final Set<String> trustedProxies;

    public ClientIpResolver(@Value("${app.network.trusted-proxies:127.0.0.1,::1,0:0:0:0:0:0:0:1}") String trusted) {
        this.trustedProxies = Arrays.stream((trusted == null ? "" : trusted).split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> normalize(s))
                .collect(Collectors.toSet());
    }

    public String resolve(HttpServletRequest request) {
        String remote = normalize(request.getRemoteAddr());
        if (!trustedProxies.contains(remote)) {
            return remote;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null) {
            for (String part : forwarded.split(",")) {
                String candidate = normalize(part.trim());
                if (isIpLiteral(candidate)) {
                    return candidate;
                }
            }
        }
        return remote;
    }

    private String normalize(String ip) {
        if (ip == null) {
            return "";
        }
        String s = ip.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("[") && s.endsWith("]") && s.length() > 2) {
            s = s.substring(1, s.length() - 1);
        }
        return s;
    }

    private boolean isIpLiteral(String s) {
        if (s == null || s.isEmpty() || s.length() > 64 || !IP_LITERAL.matcher(s).matches()) {
            return false;
        }
        return s.contains(".") || s.contains(":");
    }
}
