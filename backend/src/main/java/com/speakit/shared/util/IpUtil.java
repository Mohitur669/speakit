package com.speakit.shared.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.util.matcher.IpAddressMatcher;

import java.util.List;

/**
 * Utility for resolving client IP addresses securely behind trusted reverse proxies (Cloudflare, Render).
 */
public final class IpUtil {

    // Private/loopback ranges (matching Spring/Tomcat internal-proxies) + published Cloudflare edge CIDRs.
    private static final List<IpAddressMatcher> TRUSTED_PROXIES = List.of(
            new IpAddressMatcher("127.0.0.0/8"),
            new IpAddressMatcher("10.0.0.0/8"),
            new IpAddressMatcher("172.16.0.0/12"),
            new IpAddressMatcher("192.168.0.0/16"),
            new IpAddressMatcher("::1/128"),
            new IpAddressMatcher("fc00::/7"),
            new IpAddressMatcher("fe80::/10"),
            // Cloudflare IPv4
            new IpAddressMatcher("173.245.48.0/20"),
            new IpAddressMatcher("103.21.244.0/22"),
            new IpAddressMatcher("103.22.200.0/22"),
            new IpAddressMatcher("103.31.4.0/22"),
            new IpAddressMatcher("141.101.64.0/18"),
            new IpAddressMatcher("108.162.192.0/18"),
            new IpAddressMatcher("190.93.240.0/20"),
            new IpAddressMatcher("188.114.96.0/20"),
            new IpAddressMatcher("197.234.240.0/22"),
            new IpAddressMatcher("198.41.128.0/17"),
            new IpAddressMatcher("162.158.0.0/15"),
            new IpAddressMatcher("104.16.0.0/13"),
            new IpAddressMatcher("104.24.0.0/14"),
            new IpAddressMatcher("172.64.0.0/13"),
            new IpAddressMatcher("131.0.72.0/22"),
            // Cloudflare IPv6
            new IpAddressMatcher("2400:cb00::/32"),
            new IpAddressMatcher("2606:4700::/32"),
            new IpAddressMatcher("2803:f800::/32"),
            new IpAddressMatcher("2405:b500::/32"),
            new IpAddressMatcher("2405:8100::/32"),
            new IpAddressMatcher("2a06:98c0::/29"),
            new IpAddressMatcher("2c0f:f248::/32")
    );

    private IpUtil() {
        // Prevent instantiation
    }

    /**
     * Extracts the verified client IP address.
     * Trusts Cloudflare's CF-Connecting-IP and True-Client-IP headers only when the
     * direct socket peer (remoteAddr) is an authorized private or Cloudflare proxy.
     *
     * @param request the HTTP servlet request
     * @return the resolved client IP
     */
    public static String getClientIp(HttpServletRequest request) {
        if (request == null) {
            return "0.0.0.0";
        }

        String remoteAddr = request.getRemoteAddr();
        if (isTrustedProxy(remoteAddr)) {
            String cfIp = request.getHeader("CF-Connecting-IP");
            if (cfIp != null && !cfIp.isBlank()) {
                return cfIp.trim();
            }

            String trueClientIp = request.getHeader("True-Client-IP");
            if (trueClientIp != null && !trueClientIp.isBlank()) {
                return trueClientIp.trim();
            }
        }

        return remoteAddr != null && !remoteAddr.isBlank() ? remoteAddr.trim() : "0.0.0.0";
    }

    private static boolean isTrustedProxy(String remoteAddr) {
        if (remoteAddr == null || remoteAddr.isBlank()) {
            return false;
        }
        String candidate = remoteAddr.trim();
        for (IpAddressMatcher matcher : TRUSTED_PROXIES) {
            try {
                if (matcher.matches(candidate)) {
                    return true;
                }
            } catch (IllegalArgumentException ignored) {
                // Unparseable remoteAddr fails closed (not trusted)
            }
        }
        return false;
    }
}
