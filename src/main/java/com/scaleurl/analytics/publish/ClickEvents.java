package com.scaleurl.analytics.publish;

import java.time.Instant;
import java.util.UUID;

import com.scaleurl.analytics.ClickEvent;

import jakarta.servlet.http.HttpServletRequest;

public final class ClickEvents {

    private static final int USER_AGENT_LIMIT = 512;
    private static final int REFERRER_LIMIT = 2048;
    private static final int CLIENT_ADDRESS_LIMIT = 64;

    private ClickEvents() {
    }

    public static ClickEvent from(String shortCode, HttpServletRequest request) {
        return new ClickEvent(
                UUID.randomUUID(),
                shortCode,
                Instant.now(),
                clip(request.getHeader("User-Agent"), USER_AGENT_LIMIT),
                clip(request.getHeader("Referer"), REFERRER_LIMIT),
                clip(request.getRemoteAddr(), CLIENT_ADDRESS_LIMIT)
        );
    }

    private static String clip(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
