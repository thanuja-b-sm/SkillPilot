package com.skillpilot.service;

import lombok.Builder;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;
import java.net.URI;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/**
 * Hardened SSRF-safe HTTP learning-resource verifier (http-verifier-v2).
 *
 * Security guarantees:
 * - Strictly HTTP/HTTPS schemes only; rejects userinfo, alternate numeric IP encodings, and empty hosts.
 * - Bounded DNS resolution (2s timeout) via a fixed daemon ThreadPoolExecutor (max 4 threads, queue 16).
 * - Validates EVERY resolved IPv4/IPv6 address; rejects mixed public/private DNS responses.
 * - Eliminates DNS rebinding (TOCTOU): opens raw Socket(Proxy.NO_PROXY) directly to the validated
 *   pinned InetAddress without re-resolving the hostname.
 * - Preserves HTTP Host header, TLS SNI, certificate-chain verification, and HTTPS endpoint
 *   identification against the original hostname.
 * - Explicitly bypasses all JVM/system proxy settings via Proxy.NO_PROXY.
 * - Follows redirects manually (max 3 hops), re-resolving, re-validating, and re-pinning every hop.
 * - Bounds GET fallback response body strictly using actual bytes read (max 64 KB).
 * - Never treats 403 or 429 automatically as dead (MANUAL_REVIEW_REQUIRED).
 * - Prevents duplicate concurrent checks per resource ID.
 */
@Component
@Slf4j
public class LearningResourceHttpVerifier {

    public static final String VERIFIER_VERSION = "http-verifier-v2";
    public static final int DNS_TIMEOUT_MS = 2000;
    public static final int CONNECT_TIMEOUT_MS = 3000;
    public static final int READ_TIMEOUT_MS = 5000;
    public static final int MAX_REDIRECTS = 3;
    public static final int MAX_BODY_BYTES = 65536;
    private static final int MAX_HEADER_BYTES = 16384;

    private static final Pattern HEX_OR_DECIMAL_SINGLE_LABEL = Pattern.compile("^(0x[0-9a-fA-F]+|\\d+)$");
    private static final Pattern OCTAL_DOTTED_IPV4 = Pattern.compile("^0\\d+(\\.\\d+){1,3}$|.*\\.0\\d+.*");

    private static final AtomicInteger DNS_THREAD_SEQ = new AtomicInteger(1);
    private static final ExecutorService DNS_EXECUTOR = new ThreadPoolExecutor(
            2,
            4,
            30L,
            TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(16),
            r -> {
                Thread t = new Thread(r, "skillpilot-dns-resolver-" + DNS_THREAD_SEQ.getAndIncrement());
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.AbortPolicy()
    );

    private final Set<String> inFlightResourceIds = ConcurrentHashMap.newKeySet();

    @Value
    @Builder
    public static class VerificationResult {
        String status;              // VERIFIED, UNAVAILABLE, CHECK_FAILED, REDIRECTED, MANUAL_REVIEW_REQUIRED
        String method;              // HTTP_HEAD, HTTP_GET_BOUNDED, NONE
        Integer httpStatus;
        String finalCanonicalUrl;
        String failureReason;       // sanitized, never exposes internal IPs or stack traces
        String verifierVersion;
        LocalDateTime attemptedAt;
    }

    public VerificationResult verify(String resourceId, String rawUrl) {
        LocalDateTime attemptedAt = LocalDateTime.now();
        if (resourceId != null && !inFlightResourceIds.add(resourceId)) {
            return VerificationResult.builder()
                    .status("CHECK_FAILED")
                    .method("NONE")
                    .failureReason("Verification already in progress for this resource.")
                    .verifierVersion(VERIFIER_VERSION)
                    .attemptedAt(attemptedAt)
                    .build();
        }
        try {
            return performVerification(rawUrl, attemptedAt);
        } finally {
            if (resourceId != null) {
                inFlightResourceIds.remove(resourceId);
            }
        }
    }

    protected VerificationResult performVerification(String rawUrl, LocalDateTime attemptedAt) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return blocked("Empty resource URL.", attemptedAt);
        }

        URI currentUri;
        try {
            currentUri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException e) {
            return blocked("Malformed resource URL.", attemptedAt);
        }

        String originalHost = currentUri.getHost();
        boolean redirected = false;
        String lastMethod = "HTTP_HEAD";

        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            ResolvedTarget target;
            try {
                target = validateAndPinTarget(currentUri);
            } catch (DnsResolutionTimeoutException ex) {
                return VerificationResult.builder()
                        .status("CHECK_FAILED")
                        .method("NONE")
                        .failureReason("DNS resolution timed out.")
                        .verifierVersion(VERIFIER_VERSION)
                        .attemptedAt(attemptedAt)
                        .build();
            } catch (UnsafeDestinationException ex) {
                return blocked(ex.getMessage(), attemptedAt);
            }

            try {
                HttpOutcome outcome = executePinnedRequest(target, "HEAD");
                lastMethod = "HTTP_HEAD";

                if (outcome.statusCode == 405 || outcome.statusCode == 501) {
                    outcome = executePinnedRequest(target, "GET");
                    lastMethod = "HTTP_GET_BOUNDED";
                }

                int code = outcome.statusCode;

                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    if (outcome.location == null || outcome.location.isBlank()) {
                        return VerificationResult.builder()
                                .status("REDIRECTED")
                                .method(lastMethod)
                                .httpStatus(code)
                                .finalCanonicalUrl(currentUri.toString())
                                .failureReason("Redirect response missing Location header.")
                                .verifierVersion(VERIFIER_VERSION)
                                .attemptedAt(attemptedAt)
                                .build();
                    }
                    if (hop == MAX_REDIRECTS) {
                        return VerificationResult.builder()
                                .status("MANUAL_REVIEW_REQUIRED")
                                .method(lastMethod)
                                .httpStatus(code)
                                .finalCanonicalUrl(currentUri.toString())
                                .failureReason("Too many redirects (exceeded " + MAX_REDIRECTS + " hops).")
                                .verifierVersion(VERIFIER_VERSION)
                                .attemptedAt(attemptedAt)
                                .build();
                    }
                    URI nextUri;
                    try {
                        nextUri = currentUri.resolve(outcome.location.trim());
                    } catch (IllegalArgumentException e) {
                        return blocked("Malformed redirect target URL.", attemptedAt);
                    }
                    currentUri = nextUri;
                    redirected = true;
                    continue;
                }

                if (code >= 200 && code < 300) {
                    boolean crossHost = originalHost != null
                            && currentUri.getHost() != null
                            && !originalHost.equalsIgnoreCase(currentUri.getHost());
                    return VerificationResult.builder()
                            .status(redirected && crossHost ? "REDIRECTED" : "VERIFIED")
                            .method(lastMethod)
                            .httpStatus(code)
                            .finalCanonicalUrl(currentUri.toString())
                            .failureReason(redirected && crossHost
                                    ? "Resource redirects to a different host and requires confirmation."
                                    : null)
                            .verifierVersion(VERIFIER_VERSION)
                            .attemptedAt(attemptedAt)
                            .build();
                }

                if (code == 404 || code == 410) {
                    return VerificationResult.builder()
                            .status("UNAVAILABLE")
                            .method(lastMethod)
                            .httpStatus(code)
                            .finalCanonicalUrl(currentUri.toString())
                            .failureReason("Resource returned HTTP " + code + " (not found).")
                            .verifierVersion(VERIFIER_VERSION)
                            .attemptedAt(attemptedAt)
                            .build();
                }

                if (code == 403 || code == 429) {
                    return VerificationResult.builder()
                            .status("MANUAL_REVIEW_REQUIRED")
                            .method(lastMethod)
                            .httpStatus(code)
                            .finalCanonicalUrl(currentUri.toString())
                            .failureReason("Resource returned HTTP " + code + "; automated check cannot confirm availability.")
                            .verifierVersion(VERIFIER_VERSION)
                            .attemptedAt(attemptedAt)
                            .build();
                }

                return VerificationResult.builder()
                        .status("CHECK_FAILED")
                        .method(lastMethod)
                        .httpStatus(code)
                        .finalCanonicalUrl(currentUri.toString())
                        .failureReason("Remote server returned HTTP " + code + ".")
                        .verifierVersion(VERIFIER_VERSION)
                        .attemptedAt(attemptedAt)
                        .build();

            } catch (IOException ex) {
                log.debug("HTTP verification IO error for host {}: {}", currentUri.getHost(), ex.getClass().getSimpleName());
                return VerificationResult.builder()
                        .status("CHECK_FAILED")
                        .method(lastMethod)
                        .failureReason("Network error or timeout while checking resource.")
                        .verifierVersion(VERIFIER_VERSION)
                        .attemptedAt(attemptedAt)
                        .build();
            }
        }

        return VerificationResult.builder()
                .status("MANUAL_REVIEW_REQUIRED")
                .method(lastMethod)
                .failureReason("Verification could not complete within redirect policy.")
                .verifierVersion(VERIFIER_VERSION)
                .attemptedAt(attemptedAt)
                .build();
    }

    public record ResolvedTarget(URI uri, String originalHost, int port, InetAddress pinnedAddress, boolean https) {}

    protected static final class UnsafeDestinationException extends RuntimeException {
        UnsafeDestinationException(String message) { super(message); }
    }

    protected static final class DnsResolutionTimeoutException extends RuntimeException {
        DnsResolutionTimeoutException(String message) { super(message); }
    }

    /**
     * Validates URI scheme, absence of userinfo, rejects alternate numeric IP notations,
     * resolves DNS with bounded timeout, verifies ALL returned addresses are public,
     * and returns the exact pinned InetAddress to connect to.
     */
    public ResolvedTarget validateAndPinTarget(URI uri) {
        if (uri == null) {
            throw new UnsafeDestinationException("Malformed resource URL.");
        }
        String scheme = uri.getScheme();
        if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            throw new UnsafeDestinationException("Blocked unsupported URL scheme.");
        }
        boolean https = "https".equalsIgnoreCase(scheme);
        if (uri.getRawUserInfo() != null && !uri.getRawUserInfo().isBlank()) {
            throw new UnsafeDestinationException("Blocked URL containing embedded credentials.");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new UnsafeDestinationException("Blocked URL with missing host.");
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        if ("localhost".equals(lowerHost) || lowerHost.endsWith(".localhost") || lowerHost.endsWith(".local")) {
            throw new UnsafeDestinationException("Blocked unsafe destination.");
        }
        // Reject deceptive alternate numeric IP encodings (decimal int, hex, octal-padded dotted quads)
        if (HEX_OR_DECIMAL_SINGLE_LABEL.matcher(lowerHost).matches()
                || (OCTAL_DOTTED_IPV4.matcher(lowerHost).matches() && lowerHost.chars().allMatch(c -> Character.isDigit(c) || c == '.'))) {
            throw new UnsafeDestinationException("Blocked unsafe destination.");
        }

        int port = uri.getPort() != -1 ? uri.getPort() : (https ? 443 : 80);
        if (port < 1 || port > 65535) {
            throw new UnsafeDestinationException("Blocked invalid port.");
        }

        InetAddress[] addresses = resolveHostWithTimeout(host);
        if (addresses == null || addresses.length == 0) {
            throw new UnsafeDestinationException("Could not resolve host.");
        }
        for (InetAddress addr : addresses) {
            if (!isPublicIpAddress(addr)) {
                throw new UnsafeDestinationException("Blocked unsafe destination.");
            }
        }
        return new ResolvedTarget(uri, host, port, addresses[0], https);
    }

    protected InetAddress[] resolveHostWithTimeout(String host) {
        Future<InetAddress[]> future;
        try {
            future = DNS_EXECUTOR.submit(() -> resolveHost(host));
        } catch (RejectedExecutionException ex) {
            throw new DnsResolutionTimeoutException("DNS resolver queue saturated.");
        }
        try {
            return future.get(DNS_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (TimeoutException ex) {
            future.cancel(true);
            throw new DnsResolutionTimeoutException("DNS resolution timed out.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            future.cancel(true);
            throw new DnsResolutionTimeoutException("DNS resolution interrupted.");
        } catch (ExecutionException ex) {
            throw new UnsafeDestinationException("Could not resolve host.");
        }
    }

    protected InetAddress[] resolveHost(String host) throws UnknownHostException {
        return InetAddress.getAllByName(host);
    }

    /**
     * Returns true ONLY for globally routable unicast public IPv4 / IPv6 addresses.
     */
    public static boolean isPublicIpAddress(InetAddress addr) {
        if (addr == null) return false;
        if (addr.isAnyLocalAddress()
                || addr.isLoopbackAddress()
                || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress()
                || addr.isMulticastAddress()) {
            return false;
        }
        byte[] bytes = addr.getAddress();
        if (addr instanceof Inet4Address && bytes.length == 4) {
            int b0 = bytes[0] & 0xFF;
            int b1 = bytes[1] & 0xFF;
            if (b0 == 0) return false;                               // 0.0.0.0/8
            if (b0 == 10) return false;                              // 10.0.0.0/8 (RFC1918)
            if (b0 == 127) return false;                             // 127.0.0.0/8 (loopback)
            if (b0 == 100 && b1 >= 64 && b1 <= 127) return false;    // 100.64.0.0/10 (CGNAT)
            if (b0 == 169 && b1 == 254) return false;                // 169.254.0.0/16 (link-local / metadata)
            if (b0 == 172 && b1 >= 16 && b1 <= 31) return false;     // 172.16.0.0/12 (RFC1918)
            if (b0 == 192 && b1 == 168) return false;                // 192.168.0.0/16 (RFC1918)
            if (b0 == 192 && b1 == 0 && (bytes[2] & 0xFF) == 0) return false;
            if (b0 == 198 && (b1 == 18 || b1 == 19)) return false;   // benchmarking
            if (b0 >= 224) return false;                             // multicast / reserved
        }
        if (addr instanceof Inet6Address && bytes.length == 16) {
            int b0 = bytes[0] & 0xFF;
            int b1 = bytes[1] & 0xFF;
            // Unique Local Address fc00::/7
            if ((b0 & 0xFE) == 0xFC) return false;
            // Link-local fe80::/10
            if (b0 == 0xFE && (b1 & 0xC0) == 0x80) return false;
            // IPv4-mapped IPv6 ::ffff:a.b.c.d
            boolean isMapped = true;
            for (int i = 0; i < 10; i++) {
                if (bytes[i] != 0) {
                    isMapped = false;
                    break;
                }
            }
            if (isMapped && (bytes[10] & 0xFF) == 0xFF && (bytes[11] & 0xFF) == 0xFF) {
                try {
                    byte[] v4 = new byte[]{bytes[12], bytes[13], bytes[14], bytes[15]};
                    return isPublicIpAddress(InetAddress.getByAddress(v4));
                } catch (UnknownHostException ignored) {
                    return false;
                }
            }
        }
        return true;
    }

    protected record HttpOutcome(int statusCode, String location, int bodyBytesRead) {}

    /**
     * Connects strictly to target.pinnedAddress() using Proxy.NO_PROXY.
     * For HTTPS, wraps the connected socket with SSLSocket preserving SNI, certificate chain
     * verification, and HTTPS endpoint identification (hostname verification) against originalHost.
     */
    protected HttpOutcome executePinnedRequest(ResolvedTarget target, String method) throws IOException {
        try (Socket rawSocket = new Socket(Proxy.NO_PROXY)) {
            rawSocket.connect(new InetSocketAddress(target.pinnedAddress(), target.port()), CONNECT_TIMEOUT_MS);
            rawSocket.setSoTimeout(READ_TIMEOUT_MS);

            Socket transport = rawSocket;
            if (target.https()) {
                SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
                SSLSocket sslSocket = (SSLSocket) factory.createSocket(
                        rawSocket, target.originalHost(), target.port(), true);
                SSLParameters params = sslSocket.getSSLParameters();
                params.setEndpointIdentificationAlgorithm("HTTPS");
                params.setServerNames(List.of(new SNIHostName(target.originalHost())));
                sslSocket.setSSLParameters(params);
                sslSocket.startHandshake();
                transport = sslSocket;
            }

            try (Socket active = transport;
                 OutputStream out = active.getOutputStream();
                 InputStream in = new BufferedInputStream(active.getInputStream())) {

                String path = target.uri().getRawPath();
                if (path == null || path.isBlank()) path = "/";
                if (target.uri().getRawQuery() != null && !target.uri().getRawQuery().isBlank()) {
                    path = path + "?" + target.uri().getRawQuery();
                }

                boolean defaultPort = (target.https() && target.port() == 443) || (!target.https() && target.port() == 80);
                String hostHeader = defaultPort ? target.originalHost() : target.originalHost() + ":" + target.port();

                StringBuilder req = new StringBuilder();
                req.append(method).append(' ').append(path).append(" HTTP/1.1\r\n");
                req.append("Host: ").append(hostHeader).append("\r\n");
                req.append("User-Agent: SkillPilot-LinkVerifier/2.0\r\n");
                if ("GET".equals(method)) {
                    req.append("Range: bytes=0-").append(MAX_BODY_BYTES - 1).append("\r\n");
                }
                req.append("Connection: close\r\n\r\n");
                out.write(req.toString().getBytes(StandardCharsets.US_ASCII));
                out.flush();

                return parseResponse(in, "GET".equals(method));
            }
        }
    }

    static HttpOutcome parseResponse(InputStream in, boolean drainBody) throws IOException {
        String statusLine = readLineBounded(in, 2048);
        if (statusLine == null || statusLine.isBlank()) {
            throw new IOException("Empty HTTP status line.");
        }
        String[] parts = statusLine.split(" ");
        if (parts.length < 2) {
            throw new IOException("Malformed HTTP status line.");
        }
        int statusCode;
        try {
            statusCode = Integer.parseInt(parts[1].trim());
        } catch (NumberFormatException e) {
            throw new IOException("Invalid HTTP status code.");
        }

        String location = null;
        int headerBytes = 0;
        String line;
        while ((line = readLineBounded(in, 4096)) != null && !line.isEmpty()) {
            headerBytes += line.length();
            if (headerBytes > MAX_HEADER_BYTES) {
                throw new IOException("HTTP response headers exceeded maximum allowed size.");
            }
            int colon = line.indexOf(':');
            if (colon > 0) {
                String name = line.substring(0, colon).trim();
                if ("Location".equalsIgnoreCase(name)) {
                    location = line.substring(colon + 1).trim();
                }
            }
        }

        int totalBodyBytes = 0;
        if (drainBody) {
            byte[] buf = new byte[4096];
            while (totalBodyBytes < MAX_BODY_BYTES) {
                int toRead = Math.min(buf.length, MAX_BODY_BYTES - totalBodyBytes);
                int n = in.read(buf, 0, toRead);
                if (n == -1) break;
                totalBodyBytes += n;
            }
        }
        return new HttpOutcome(statusCode, location, totalBodyBytes);
    }

    private static String readLineBounded(InputStream in, int maxLen) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(128);
        int prev = -1;
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') {
                byte[] arr = out.toByteArray();
                int len = arr.length;
                if (len > 0 && arr[len - 1] == '\r') len--;
                return new String(arr, 0, len, StandardCharsets.ISO_8859_1);
            }
            if (out.size() >= maxLen) {
                throw new IOException("HTTP line exceeded maximum allowed length.");
            }
            out.write(b);
            prev = b;
        }
        if (prev == -1 && out.size() == 0) return null;
        return out.toString(StandardCharsets.ISO_8859_1);
    }

    private VerificationResult blocked(String reason, LocalDateTime attemptedAt) {
        return VerificationResult.builder()
                .status("MANUAL_REVIEW_REQUIRED")
                .method("NONE")
                .failureReason(reason)
                .verifierVersion(VERIFIER_VERSION)
                .attemptedAt(attemptedAt)
                .build();
    }
}
