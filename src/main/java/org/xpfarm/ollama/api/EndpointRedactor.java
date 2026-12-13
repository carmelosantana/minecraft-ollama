package org.xpfarm.ollama.api;

import java.net.URI;
import java.net.URISyntaxException;

/**
 * Makes an endpoint URL safe to log or show: credentials in the userinfo part and every query value
 * (API keys are often passed as {@code ?key=...}) are replaced with {@code ***}; the fragment is
 * dropped. Scheme, host, port and path stay so operators can still tell which server is meant.
 */
public final class EndpointRedactor {

    private EndpointRedactor() {}

    public static String redact(String endpoint) {
        if (endpoint == null) {
            return "";
        }
        String raw = endpoint.trim();
        try {
            URI uri = new URI(raw);
            if (uri.getScheme() == null || uri.getRawAuthority() == null) {
                return fallback(raw);
            }
            StringBuilder out = new StringBuilder(uri.getScheme()).append("://");
            if (uri.getRawUserInfo() != null) {
                out.append("***@");
            }
            String authority = uri.getRawAuthority();
            int at = authority.lastIndexOf('@');
            out.append(at >= 0 ? authority.substring(at + 1) : authority);
            if (uri.getRawPath() != null) {
                out.append(uri.getRawPath());
            }
            if (uri.getRawQuery() != null) {
                out.append('?').append(redactQuery(uri.getRawQuery()));
            }
            return out.toString();
        } catch (URISyntaxException e) {
            return fallback(raw);
        }
    }

    private static String redactQuery(String query) {
        StringBuilder out = new StringBuilder();
        for (String pair : query.split("&", -1)) {
            if (out.length() > 0) {
                out.append('&');
            }
            int eq = pair.indexOf('=');
            out.append(eq >= 0 ? pair.substring(0, eq) + "=***" : "***");
        }
        return out.toString();
    }

    /** For strings that are not parseable URIs: still strip anything that looks like userinfo or a query. */
    private static String fallback(String raw) {
        String noUser = raw.replaceAll("//[^/@\\s]*@", "//***@");
        int q = noUser.indexOf('?');
        String noQuery = q >= 0 ? noUser.substring(0, q) + "?***" : noUser;
        int hash = noQuery.indexOf('#');
        return hash >= 0 ? noQuery.substring(0, hash) : noQuery;
    }
}
