package com.scaleurl.ratelimit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Resolves the client address used as a rate-limit key.
 *
 * <p>The socket address is the client unless that socket belongs to a proxy listed in
 * {@code scaleurl.rate-limit.trusted-proxies}. An untrusted caller cannot change its bucket by
 * sending {@code X-Forwarded-For}. When the socket is a trusted proxy, the client is the nearest
 * address in {@code X-Forwarded-For} that is not itself a trusted proxy, walking from the right.
 * That is the address the trusted proxy appended, not an address the caller invented at the left
 * of the header. Invalid hops are ignored. If no usable address remains, the key is {@code unknown}.
 */
public final class ClientAddresses {

    private ClientAddresses() {
    }

    public static String resolve(HttpServletRequest request, Set<String> trustedProxies) {
        String remote = literalOrNull(request.getRemoteAddr());
        if (remote == null || !trustedProxies.contains(remote)) {
            return remote == null ? "unknown" : remote;
        }
        List<String> chain = forwarded(request.getHeader("X-Forwarded-For"));
        chain.add(remote);
        for (int index = chain.size() - 1; index >= 0; index--) {
            if (!trustedProxies.contains(chain.get(index))) {
                return chain.get(index);
            }
        }
        return remote;
    }

    public static String canonicalize(String raw) {
        String literal = literalOrNull(raw);
        return literal == null ? raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT) : literal;
    }

    public static boolean isLiteral(String value) {
        return value != null && (isIpv4(value) || isIpv6(value));
    }

    private static List<String> forwarded(String header) {
        List<String> hops = new ArrayList<>();
        if (header == null || header.isBlank()) {
            return hops;
        }
        for (String part : header.split(",")) {
            String literal = literalOrNull(part);
            if (literal != null) {
                hops.add(literal);
            }
        }
        return hops;
    }

    private static String literalOrNull(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.length() >= 2 && value.charAt(0) == '"' && value.charAt(value.length() - 1) == '"') {
            value = value.substring(1, value.length() - 1).trim();
        }
        if (value.startsWith("[") && value.contains("]")) {
            value = value.substring(1, value.indexOf(']')).trim();
        }
        int colon = value.lastIndexOf(':');
        if (colon > 0 && value.indexOf(':') == colon) {
            String host = value.substring(0, colon);
            String port = value.substring(colon + 1);
            if (isIpv4(host) && isPort(port)) {
                value = host;
            }
        }
        value = value.toLowerCase(Locale.ROOT);
        return isLiteral(value) ? value : null;
    }

    private static boolean isIpv4(String value) {
        String[] parts = value.split("\\.", -1);
        if (parts.length != 4) {
            return false;
        }
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3 || (part.length() > 1 && part.charAt(0) == '0')) {
                return false;
            }
            int octet = 0;
            for (int index = 0; index < part.length(); index++) {
                char character = part.charAt(index);
                if (character < '0' || character > '9') {
                    return false;
                }
                octet = (octet * 10) + (character - '0');
            }
            if (octet > 255) {
                return false;
            }
        }
        return true;
    }

    private static boolean isIpv6(String value) {
        if (value.length() < 2 || value.length() > 39 || value.indexOf(':') < 0) {
            return false;
        }
        boolean compressed = value.contains("::");
        if (compressed && value.indexOf("::") != value.lastIndexOf("::")) {
            return false;
        }
        String[] groups = value.split(":", -1);
        if (compressed) {
            if (groups.length > 8) {
                return false;
            }
        } else if (groups.length != 8) {
            return false;
        }
        for (String group : groups) {
            if (group.length() > 4) {
                return false;
            }
            for (int index = 0; index < group.length(); index++) {
                if (!isHex(group.charAt(index))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isHex(char character) {
        return (character >= '0' && character <= '9')
                || (character >= 'a' && character <= 'f')
                || (character >= 'A' && character <= 'F');
    }

    private static boolean isPort(String value) {
        if (value.isEmpty() || value.length() > 5) {
            return false;
        }
        int port = 0;
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character < '0' || character > '9') {
                return false;
            }
            port = (port * 10) + (character - '0');
        }
        return port <= 65535;
    }
}
