package com.scaleurl.analytics;

import java.util.Locale;

public final class UserAgentClassifier {

    private UserAgentClassifier() {
    }

    public static String browser(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return "Unknown";
        }
        String value = userAgent.toLowerCase(Locale.ROOT);
        if (value.contains("edg/") || value.contains("edge/")) {
            return "Edge";
        }
        if (value.contains("opr/") || value.contains("opera")) {
            return "Opera";
        }
        if (value.contains("chrome/") || value.contains("crios/")) {
            return "Chrome";
        }
        if (value.contains("firefox/") || value.contains("fxios/")) {
            return "Firefox";
        }
        if (value.contains("safari/")) {
            return "Safari";
        }
        return "Unknown";
    }

    public static String device(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return "Unknown";
        }
        String value = userAgent.toLowerCase(Locale.ROOT);
        if (value.contains("ipad") || value.contains("tablet")) {
            return "Tablet";
        }
        if (value.contains("mobile") || value.contains("iphone") || value.contains("android")) {
            return "Mobile";
        }
        return "Desktop";
    }

    public static String referrer(String referrer) {
        if (referrer == null || referrer.isBlank()) {
            return "Unknown";
        }
        return referrer.trim();
    }
}
