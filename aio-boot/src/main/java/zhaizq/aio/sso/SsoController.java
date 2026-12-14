package zhaizq.aio.sso;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import zhaizq.aio.common.BusinessException;
import zhaizq.aio.common.annotation.Uncheck;
import zhaizq.aio.sso.entity.SsoUserEntity;
import zhaizq.aio.system.controller.BaseController.Result;

import java.net.URLEncoder;

import static java.nio.charset.StandardCharsets.UTF_8;

@RestController
@RequestMapping("/sso")
@Uncheck(verify = false)
@RequiredArgsConstructor
public class SsoController {
    private static final String SESSION_COOKIE = "AIO_SSO";
    private final SsoService service;

    @Value("${aio.sso.login-url:}")
    private String loginUrl;

    public record Login(String username, String password) {
        @Override
        public String toString() {
            return "Login[REDACTED]";
        }
    }

    public record Profile(String username, String nickname) {}

    @PostMapping(value = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Result<Void> login(@RequestBody Login login, HttpServletRequest request, HttpServletResponse response) {
        String session = service.login(login.username(), login.password());
        Cookie cookie = new Cookie(SESSION_COOKIE, session);
        cookie.setPath(request.getContextPath() + "/sso");
        cookie.setHttpOnly(true);
        cookie.setAttribute("SameSite", "Lax");
        cookie.setSecure(request.isSecure());
        cookie.setMaxAge((int) SsoService.SESSION_TTL.toSeconds());
        response.addCookie(cookie);
        return new Result<>(200, null, null);
    }

    @GetMapping("/info")
    public Result<Profile> info(@CookieValue(name = SESSION_COOKIE, required = false) String session) {
        SsoUserEntity user = service.currentUser(session);
        if (user == null) throw new BusinessException(401, "未登录");
        return new Result<>(200, new Profile(user.getUsername(), user.getNickname()), null);
    }

    @GetMapping("/auth")
    public void auth(@RequestParam("appKey") String appKey, @RequestParam("redirectUri") String redirectUri,
                     @RequestParam("sid") String sid, @CookieValue(name = SESSION_COOKIE, required = false) String session,
                     HttpServletRequest request, HttpServletResponse response) {
        String location = service.authorize(appKey, redirectUri, sid, session);
        if (location == null) {
            if (loginUrl.isBlank()) throw new BusinessException(401, "请先登录 SSO");
            // 登录后继续原授权请求。
            String returnUrl = request.getContextPath() + "/sso/auth?appKey=" + URLEncoder.encode(appKey, UTF_8)
                    + "&sid=" + URLEncoder.encode(sid, UTF_8) + "&redirectUri=" + URLEncoder.encode(redirectUri, UTF_8);
            location = loginUrl + (loginUrl.contains("?") ? "&" : "?")
                    + "returnUrl=" + URLEncoder.encode(returnUrl, UTF_8);
        }
        response.setStatus(HttpServletResponse.SC_FOUND);
        response.setHeader("Location", location);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    public Result<Void> invalidRequest() {
        return new Result<>(400, null, "SSO 请求参数错误");
    }
}
