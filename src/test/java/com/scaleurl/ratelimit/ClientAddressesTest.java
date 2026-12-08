package com.scaleurl.ratelimit;

import java.time.Duration;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClientAddressesTest {

    @Test
    void ignoresForwardedHeaderFromAnUntrustedSocket() {
        MockHttpServletRequest request = request("203.0.113.9", "198.51.100.4");

        assertThat(ClientAddresses.resolve(request, Set.of())).isEqualTo("203.0.113.9");
    }

    @Test
    void usesTheNearestUntrustedHopSeenByATrustedProxy() {
        MockHttpServletRequest request = request("10.0.0.1", "198.51.100.4, 203.0.113.9");

        assertThat(ClientAddresses.resolve(request, Set.of("10.0.0.1"))).isEqualTo("203.0.113.9");
    }

    @Test
    void skipsInvalidForwardedHops() {
        MockHttpServletRequest request = request("10.0.0.1", "not-an-ip, 203.0.113.5");

        assertThat(ClientAddresses.resolve(request, Set.of("10.0.0.1"))).isEqualTo("203.0.113.5");
    }

    @Test
    void acceptsIpv6LiteralsAndStripsAnIpv4Port() {
        MockHttpServletRequest request = request("10.0.0.1", "[2001:DB8::1], 203.0.113.5:443");

        assertThat(ClientAddresses.resolve(request, Set.of("10.0.0.1"))).isEqualTo("203.0.113.5");
        assertThat(ClientAddresses.isLiteral(ClientAddresses.canonicalize("2001:DB8::1"))).isTrue();
    }

    @Test
    void rejectsATrustedProxyThatIsNotAnIpLiteral() {
        assertThatThrownBy(() -> new RateLimitProperties(true, 10, Duration.ofSeconds(60), true, "proxy.internal"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("trusted-proxies");
    }

    private static MockHttpServletRequest request(String remoteAddress, String forwardedFor) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddress);
        request.addHeader("X-Forwarded-For", forwardedFor);
        return request;
    }
}
