package com.alice.toast;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

final class UpdatePolicy {
    static final class Source {
        final String name;
        final String url;
        final boolean allowRedirect;

        Source(String name, String url, boolean allowRedirect) {
            this.name = name;
            this.url = url;
            this.allowRedirect = allowRedirect;
        }
    }

    private static final Pattern MIRROR_PREFIX = Pattern.compile("^https://[a-z0-9.-]+/$");
    private static final Pattern FALLBACK_BASE = Pattern.compile(
        "^https://github\\.com/Brhiza/[A-Za-z0-9_.-]+/releases/download/[A-Za-z0-9_.-]+/([A-Za-z0-9_][A-Za-z0-9_.-]*\\.apk)$"
    );

    static boolean due(boolean automatic,int pending,int installed,long last,long now) {
        return (automatic || pending>=installed) && (last==0 || now<last || now-last>=86400000L);
    }

    static boolean notify(int installed,int latest,boolean automatic,int pending,int shown) {
        return latest>installed && latest>shown && (automatic || pending>=installed);
    }

    static boolean valid(String id,String pkg,String actualId,String actualPackage,String version,
                         String file,String url,int code) {
        return id.equals(actualId) && pkg.equals(actualPackage) && code>0
            && version.matches("[0-9]+\\.[0-9]+\\.[0-9]+")
            && file.matches("[a-zA-Z0-9_][a-zA-Z0-9_.-]*\\.apk")
            && url.equals(endpoint(id)+version+"/"+file);
    }

    static String endpoint(String id) {
        return "https://download.tusi.cc/apps/"+id+"/android/";
    }

    static List<String> manifestEndpoints(String id) {
        return Collections.unmodifiableList(Arrays.asList(
            "https://download.tusi.cc/apps/" + id + "/android/latest.json",
            "https://tusi.cc/apps/" + id + "/android/latest.json"
        ));
    }

    private static boolean isBlockedHost(String rawHost) {
        if (rawHost == null || rawHost.isEmpty()) return true;
        String host = rawHost.toLowerCase(Locale.ROOT);
        if (host.startsWith("[") && host.endsWith("]")) {
            host = host.substring(1, host.length() - 1);
        }
        if (host.equals("localhost") || host.endsWith(".localhost") || host.endsWith(".local")) {
            return true;
        }
        if (host.equals("::1") || host.equals("0:0:0:0:0:0:0:1") || host.equals("::")) {
            return true;
        }
        if (host.indexOf(':') >= 0) {
            return host.startsWith("fc") || host.startsWith("fd")
                || host.startsWith("fe8") || host.startsWith("fe9")
                || host.startsWith("fea") || host.startsWith("feb");
        }
        String[] parts = host.split("\\.", -1);
        if (parts.length == 4) {
            int[] octets = new int[4];
            boolean allNum = true;
            for (int i = 0; i < 4; i++) {
                if (parts[i].isEmpty() || parts[i].length() > 3) {
                    allNum = false;
                    break;
                }
                for (int j = 0; j < parts[i].length(); j++) {
                    char c = parts[i].charAt(j);
                    if (c < '0' || c > '9') {
                        allNum = false;
                        break;
                    }
                }
                if (!allNum) break;
                octets[i] = Integer.parseInt(parts[i]);
                if (octets[i] > 255) {
                    allNum = false;
                    break;
                }
            }
            if (allNum) {
                int a = octets[0], b = octets[1];
                if (a == 0 || a == 10 || a == 127) return true;
                if (a == 169 && b == 254) return true;
                if (a == 172 && b >= 16 && b <= 31) return true;
                if (a == 192 && b == 168) return true;
            }
        }
        return false;
    }

    static boolean validMirrorPrefix(String prefix) {
        if (prefix == null || !MIRROR_PREFIX.matcher(prefix).matches()) return false;
        try {
            URI uri = URI.create(prefix);
            return "https".equals(uri.getScheme())
                && uri.getHost() != null
                && !uri.getHost().isEmpty()
                && !isBlockedHost(uri.getHost())
                && uri.getRawUserInfo() == null
                && uri.getPort() == -1
                && "/".equals(uri.getRawPath())
                && uri.getRawQuery() == null
                && uri.getRawFragment() == null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    static boolean validFallbackUrl(String fallbackUrl, String file) {
        if (fallbackUrl == null || file == null || file.isEmpty()) return false;
        if (fallbackUrl.contains("?") || fallbackUrl.contains("#") || fallbackUrl.contains("..")) return false;
        java.util.regex.Matcher matcher = FALLBACK_BASE.matcher(fallbackUrl);
        if (!matcher.matches() || !file.equals(matcher.group(1))) return false;
        try {
            URI uri = URI.create(fallbackUrl);
            return "https".equals(uri.getScheme())
                && "github.com".equals(uri.getHost())
                && uri.getRawUserInfo() == null
                && uri.getPort() == -1
                && uri.getRawQuery() == null
                && uri.getRawFragment() == null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    static List<Source> candidateSources(String apkUrl, String fallbackUrl, String file, List<Source> remoteMirrors) {
        List<Source> result = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        if (validFallbackUrl(fallbackUrl, file)) {
            if (remoteMirrors != null) {
                for (Source m : remoteMirrors) {
                    if (m != null && m.name != null && !m.name.trim().isEmpty() && validMirrorPrefix(m.url)) {
                        String full = m.url + fallbackUrl;
                        if (seen.add(full)) {
                            result.add(new Source(m.name.trim(), full, true));
                        }
                    }
                }
            }
            if (apkUrl != null && !apkUrl.isEmpty() && seen.add(apkUrl)) {
                result.add(new Source("吐司主线路", apkUrl, false));
            }
            if (seen.add(fallbackUrl)) {
                result.add(new Source("GitHub 直连", fallbackUrl, true));
            }
        } else if (apkUrl != null && !apkUrl.isEmpty()) {
            result.add(new Source("吐司主线路", apkUrl, false));
        }
        return result;
    }

    static String resolveSafeRedirect(String currentUrl, String location, boolean allowLocalHttp) {
        if (location == null || location.trim().isEmpty()) return null;
        try {
            URI base = URI.create(currentUrl);
            URI target = base.resolve(location.trim());
            String scheme = target.getScheme();
            String host = target.getHost();
            if (scheme == null || host == null || host.isEmpty() || target.getRawUserInfo() != null) {
                return null;
            }
            if ("https".equalsIgnoreCase(scheme)) {
                return isBlockedHost(host) ? null : target.toString();
            }
            if (allowLocalHttp && "http".equalsIgnoreCase(scheme) && "127.0.0.1".equals(host)) {
                return target.toString();
            }
            return null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
