package zhaizq.aio._config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.Set;

/** 仅在本地校验台使用分区 Cookie，避免与同名的普通页面会话混用。 */
@Component
@Profile("local")
public class SsoConsoleCookieFilter extends OncePerRequestFilter {
    private static final String PREFIX = "AIO_FRAME_";
    private static final Set<String> PATHS = Set.of(
            "/system/user/info", "/system/user/logout", "/sso/biz/auth", "/sso/biz/ticket",
            "/sso/auth", "/sso/login", "/sso/logout");

    private static boolean sessionCookie(String name) {
        return name.equals("X-Token") || name.equals("SSO_TOKEN") || name.startsWith("sso_tx_");
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String host = request.getServerName();
        if (!"127.0.0.1".equals(host) && !"localhost".equals(host)) return true;
        if (!PATHS.contains(request.getServletPath())) return true;
        // 导航和 302 由浏览器标记为 iframe，页面内的 fetch 则显式标记。
        return !"iframe".equals(request.getHeader("Sec-Fetch-Dest"))
                && !"1".equals(request.getHeader("X-Aio-Sso-Frame"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        var frameRequest = new HttpServletRequestWrapper(request) {
            @Override
            public Cookie[] getCookies() {
                Cookie[] cookies = super.getCookies();
                if (cookies == null) return null;
                return Arrays.stream(cookies)
                        .filter(cookie -> !sessionCookie(cookie.getName()))
                        .map(cookie -> {
                            String name = cookie.getName();
                            if (!name.startsWith(PREFIX)) return cookie;
                            String original = name.substring(PREFIX.length());
                            return sessionCookie(original) ? new Cookie(original, cookie.getValue()) : cookie;
                        })
                        .toArray(Cookie[]::new);
            }
        };
        var frameResponse = new HttpServletResponseWrapper(response) {
            @Override
            public void addCookie(Cookie cookie) {
                if (!sessionCookie(cookie.getName())) {
                    super.addCookie(cookie);
                    return;
                }
                Cookie scoped = new Cookie(PREFIX + cookie.getName(), cookie.getValue());
                scoped.setPath(cookie.getPath());
                scoped.setMaxAge(cookie.getMaxAge());
                scoped.setHttpOnly(true);
                scoped.setSecure(true);
                scoped.setAttribute("SameSite", "None");
                scoped.setAttribute("Partitioned", "");
                super.addCookie(scoped);
            }
        };
        chain.doFilter(frameRequest, frameResponse);
    }
}
