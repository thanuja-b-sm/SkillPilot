package com.skillpilot.service;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LearningResourceHttpVerifierTest {

    private LearningResourceHttpVerifier stubVerifier(
            Map<String, InetAddress[]> dns,
            Map<String, LearningResourceHttpVerifier.HttpOutcome> responses) {
        return new LearningResourceHttpVerifier() {
            @Override
            protected InetAddress[] resolveHost(String host) throws UnknownHostException {
                if (dns.containsKey(host)) {
                    return dns.get(host);
                }
                if (host.matches("\\d+\\.\\d+\\.\\d+\\.\\d+")) {
                    return new InetAddress[]{InetAddress.getByName(host)};
                }
                return new InetAddress[]{InetAddress.getByAddress(new byte[]{93, (byte) 184, (byte) 216, 34})};
            }

            @Override
            protected HttpOutcome executePinnedRequest(ResolvedTarget target, String method) throws IOException {
                String key = method + " " + target.uri().toString();
                if (responses.containsKey(key)) {
                    return responses.get(key);
                }
                throw new IOException("Simulated timeout");
            }
        };
    }

    @Test
    void verifies200HeadAsVerifiedAndPinsExactValidatedAddress() {
        List<InetAddress> connectedIps = new ArrayList<>();
        var v = new LearningResourceHttpVerifier() {
            @Override
            protected InetAddress[] resolveHost(String host) throws UnknownHostException {
                return new InetAddress[]{InetAddress.getByAddress(new byte[]{93, (byte) 184, (byte) 216, 34})};
            }

            @Override
            protected HttpOutcome executePinnedRequest(ResolvedTarget target, String method) {
                connectedIps.add(target.pinnedAddress());
                return new HttpOutcome(200, null, 0);
            }
        };
        var r = v.verify("res-1", "https://docs.python.org/3/tutorial/");
        assertThat(r.getStatus()).isEqualTo("VERIFIED");
        assertThat(r.getMethod()).isEqualTo("HTTP_HEAD");
        assertThat(r.getHttpStatus()).isEqualTo(200);
        assertThat(r.getVerifierVersion()).isEqualTo(LearningResourceHttpVerifier.VERIFIER_VERSION);
        assertThat(connectedIps).hasSize(1);
        assertThat(connectedIps.get(0).getHostAddress()).isEqualTo("93.184.216.34");
    }

    @Test
    void rejectsMixedPublicAndPrivateDnsResponseBeforeConnecting() throws Exception {
        List<InetAddress> connectedIps = new ArrayList<>();
        var v = new LearningResourceHttpVerifier() {
            @Override
            protected InetAddress[] resolveHost(String host) throws UnknownHostException {
                return new InetAddress[]{
                        InetAddress.getByAddress(new byte[]{93, (byte) 184, (byte) 216, 34}),
                        InetAddress.getByAddress(new byte[]{10, 0, 0, 8})
                };
            }

            @Override
            protected HttpOutcome executePinnedRequest(ResolvedTarget target, String method) {
                connectedIps.add(target.pinnedAddress());
                return new HttpOutcome(200, null, 0);
            }
        };
        var r = v.verify("mix-1", "https://mixed-dns.example.org/");
        assertThat(r.getStatus()).isEqualTo("MANUAL_REVIEW_REQUIRED");
        assertThat(r.getFailureReason()).contains("Blocked unsafe destination");
        assertThat(connectedIps).isEmpty();
    }

    @Test
    void fallsBackToBoundedGetWhenHeadNotAllowed() {
        var v = stubVerifier(Map.of(), Map.of(
                "HEAD https://example.org/guide", new LearningResourceHttpVerifier.HttpOutcome(405, null, 0),
                "GET https://example.org/guide", new LearningResourceHttpVerifier.HttpOutcome(200, null, 128)
        ));
        var r = v.verify("res-2", "https://example.org/guide");
        assertThat(r.getStatus()).isEqualTo("VERIFIED");
        assertThat(r.getMethod()).isEqualTo("HTTP_GET_BOUNDED");
    }

    @Test
    void marks404AsUnavailableAnd403Or429AsManualReviewRequired() {
        var v = stubVerifier(Map.of(), Map.of(
                "HEAD https://example.org/gone", new LearningResourceHttpVerifier.HttpOutcome(404, null, 0),
                "HEAD https://example.org/botwall", new LearningResourceHttpVerifier.HttpOutcome(403, null, 0),
                "HEAD https://example.org/ratelimit", new LearningResourceHttpVerifier.HttpOutcome(429, null, 0),
                "HEAD https://example.org/error", new LearningResourceHttpVerifier.HttpOutcome(503, null, 0)
        ));
        assertThat(v.verify("r404", "https://example.org/gone").getStatus()).isEqualTo("UNAVAILABLE");
        assertThat(v.verify("r403", "https://example.org/botwall").getStatus()).isEqualTo("MANUAL_REVIEW_REQUIRED");
        assertThat(v.verify("r429", "https://example.org/ratelimit").getStatus()).isEqualTo("MANUAL_REVIEW_REQUIRED");
        assertThat(v.verify("r503", "https://example.org/error").getStatus()).isEqualTo("CHECK_FAILED");
    }

    @Test
    void blocksUnsafeSchemesPrivateIpsAlternateNumericEncodingsAndRedirectsToLoopback() throws Exception {
        var v = stubVerifier(
                Map.of(
                        "private.test", new InetAddress[]{InetAddress.getByAddress(new byte[]{10, 0, 0, 5})},
                        "meta.test", new InetAddress[]{InetAddress.getByAddress(new byte[]{(byte) 169, (byte) 254, (byte) 169, (byte) 254})},
                        "public.test", new InetAddress[]{InetAddress.getByAddress(new byte[]{93, (byte) 184, (byte) 216, 34})}
                ),
                Map.of(
                        "HEAD https://public.test/evil-redir", new LearningResourceHttpVerifier.HttpOutcome(302, "http://127.0.0.1:8080/admin", 0)
                )
        );
        assertThat(v.verify("s1", "file:///etc/passwd").getStatus()).isEqualTo("MANUAL_REVIEW_REQUIRED");
        assertThat(v.verify("s2", "http://localhost:8080/api").getStatus()).isEqualTo("MANUAL_REVIEW_REQUIRED");
        assertThat(v.verify("s3", "http://private.test/secret").getStatus()).isEqualTo("MANUAL_REVIEW_REQUIRED");
        assertThat(v.verify("s4", "http://meta.test/latest/meta-data").getStatus()).isEqualTo("MANUAL_REVIEW_REQUIRED");
        assertThat(v.verify("s5", "https://public.test/evil-redir").getStatus()).isEqualTo("MANUAL_REVIEW_REQUIRED");
        assertThat(v.verify("s5", "https://public.test/evil-redir").getFailureReason()).contains("Blocked unsafe destination");
        // Alternate numeric IP encodings
        assertThat(v.verify("alt1", "http://2130706433/").getStatus()).isEqualTo("MANUAL_REVIEW_REQUIRED");
        assertThat(v.verify("alt2", "http://0x7f000001/").getStatus()).isEqualTo("MANUAL_REVIEW_REQUIRED");
        assertThat(v.verify("alt3", "http://0177.0.0.1/").getStatus()).isEqualTo("MANUAL_REVIEW_REQUIRED");
    }

    @Test
    void enforcesCompleteRfc1918AndIpv6Boundaries() throws Exception {
        assertThat(LearningResourceHttpVerifier.isPublicIpAddress(InetAddress.getByName("172.15.255.255"))).isTrue();
        assertThat(LearningResourceHttpVerifier.isPublicIpAddress(InetAddress.getByName("172.16.0.0"))).isFalse();
        assertThat(LearningResourceHttpVerifier.isPublicIpAddress(InetAddress.getByName("172.31.255.255"))).isFalse();
        assertThat(LearningResourceHttpVerifier.isPublicIpAddress(InetAddress.getByName("172.32.0.0"))).isTrue();
        assertThat(LearningResourceHttpVerifier.isPublicIpAddress(InetAddress.getByName("100.64.0.1"))).isFalse();
        assertThat(LearningResourceHttpVerifier.isPublicIpAddress(InetAddress.getByName("fc00::1"))).isFalse();
        assertThat(LearningResourceHttpVerifier.isPublicIpAddress(InetAddress.getByName("fe80::1"))).isFalse();
        byte[] mappedLoopback = new byte[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, (byte) 0xff, (byte) 0xff, 127, 0, 0, 1};
        assertThat(LearningResourceHttpVerifier.isPublicIpAddress(InetAddress.getByAddress(mappedLoopback))).isFalse();
    }

    @Test
    void boundsGetFallbackBodyReadingUsingActualBytesRead() throws Exception {
        String header = "HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\n\r\n";
        byte[] hugeBody = "A".repeat(100_000).getBytes(StandardCharsets.US_ASCII);
        byte[] full = new byte[header.length() + hugeBody.length];
        System.arraycopy(header.getBytes(StandardCharsets.ISO_8859_1), 0, full, 0, header.length());
        System.arraycopy(hugeBody, 0, full, header.length(), hugeBody.length);

        var outcome = LearningResourceHttpVerifier.parseResponse(new ByteArrayInputStream(full), true);
        assertThat(outcome.statusCode()).isEqualTo(200);
        assertThat(outcome.bodyBytesRead()).isEqualTo(LearningResourceHttpVerifier.MAX_BODY_BYTES);
    }

    @Test
    void dnsTimeoutProducesBoundedCheckFailedResult() {
        var v = new LearningResourceHttpVerifier() {
            @Override
            protected InetAddress[] resolveHostWithTimeout(String host) {
                throw new DnsResolutionTimeoutException("DNS resolution timed out.");
            }
        };
        var r = v.verify("dns-to", "https://slow-dns.example.org/");
        assertThat(r.getStatus()).isEqualTo("CHECK_FAILED");
        assertThat(r.getFailureReason()).contains("DNS resolution timed out");
    }
}
