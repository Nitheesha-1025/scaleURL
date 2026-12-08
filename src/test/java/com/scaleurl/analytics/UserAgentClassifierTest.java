package com.scaleurl.analytics;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UserAgentClassifierTest {

    @Test
    void classifiesBlankValuesAsUnknown() {
        assertThat(UserAgentClassifier.browser(null)).isEqualTo("Unknown");
        assertThat(UserAgentClassifier.browser("  ")).isEqualTo("Unknown");
        assertThat(UserAgentClassifier.device("")).isEqualTo("Unknown");
        assertThat(UserAgentClassifier.referrer(null)).isEqualTo("Unknown");
    }

    @Test
    void classifiesEdgeBeforeChromeAndSafari() {
        String edge = "Mozilla/5.0 Chrome/120.0.0.0 Safari/537.36 Edg/120.0.0.0";

        assertThat(UserAgentClassifier.browser(edge)).isEqualTo("Edge");
        assertThat(UserAgentClassifier.browser("Mozilla/5.0 Chrome/120.0.0.0 Safari/537.36")).isEqualTo("Chrome");
        assertThat(UserAgentClassifier.browser("Mozilla/5.0 Safari/605.1.15")).isEqualTo("Safari");
        assertThat(UserAgentClassifier.browser("Mozilla/5.0 Firefox/121.0")).isEqualTo("Firefox");
        assertThat(UserAgentClassifier.browser("k6-scaleurl")).isEqualTo("Unknown");
    }

    @Test
    void classifiesPhonesTabletsAndDesktops() {
        assertThat(UserAgentClassifier.device("Mozilla/5.0 iPhone Mobile/15E148")).isEqualTo("Mobile");
        assertThat(UserAgentClassifier.device("Mozilla/5.0 iPad")).isEqualTo("Tablet");
        assertThat(UserAgentClassifier.device("Mozilla/5.0 Chrome/120.0.0.0")).isEqualTo("Desktop");
    }
}
