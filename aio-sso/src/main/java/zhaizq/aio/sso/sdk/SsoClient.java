package zhaizq.aio.sso.sdk;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;

/** 可在同一项目内复用。每次登录的事务仅保存在浏览器中。 */
public final class SsoClient {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();
    private final SsoConfig config;

    public SsoClient(SsoConfig config) {
        this.config = config;
    }

    public void auth(String redirectUri, HttpServletResponse response) {
        String sso_tx_id = UUID.randomUUID().toString();
        String sid = digest(sso_tx_id);
        String location = config.getServerUrl() + "/sso/auth?appKey=" + URLEncoder.encode(config.getAppKey(), UTF_8)
                + "&sid=" + sid + "&redirectUri=" + URLEncoder.encode(redirectUri, UTF_8);
        response.addCookie(transaction(sid, sso_tx_id, redirectUri.startsWith("https://"), 600));
        response.setHeader("Cache-Control", "no-store");
        response.setStatus(HttpServletResponse.SC_FOUND);
        response.setHeader("Location", location);
    }

    public SsoUser ticket(String ticket, String sid, HttpServletRequest request, HttpServletResponse response) {
        consumeTransaction(sid, request, response);
        return post("ticket", JSONObject.of("ticket", ticket, "sid", sid)).getObject("data", SsoUser.class);
    }

    private static void consumeTransaction(String sid, HttpServletRequest request, HttpServletResponse response) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (cookie.getName().equals("sso_tx_" + sid) && digest(cookie.getValue()).equals(sid)) {
//                    response.addCookie(transaction(sid, request.isSecure(), 0));
                    return;
                }
            }
        }
        throw new SsoException(401, "登录事务已过期或与当前浏览器不匹配");
    }

    /** 会话无效或与 openId 不匹配时返回 false，通信异常抛出 SsoException。 */
    public boolean check(Long openId, String token) {
        return post("check", JSONObject.of("openId", openId, "token", token)).getBooleanValue("data");
    }

    public void logout(String token) {
        post("logout", JSONObject.of("token", token));
    }

    private JSONObject post(String action, JSONObject body) {
        body.put("appKey", config.getAppKey());
        body.put("appSecret", config.getAppSecret());
        HttpRequest request = HttpRequest.newBuilder(URI.create(config.getServerUrl() + "/openapi/sso/" + action))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.toJSONString(body))).build();
        try {
            var response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(UTF_8));
            if (response.statusCode() != 200) {
                throw new SsoException(response.statusCode(), "SSO 请求失败");
            }
            JSONObject result = JSON.parseObject(response.body());
            if (result == null || !(result.get("code") instanceof Number code)) {
                throw new SsoException(502, "无效的 SSO 响应");
            }
            if (code.intValue() != 200) {
                throw new SsoException(code.intValue(), result.getString("msg"));
            }
            return result;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SsoException("SSO 请求被中断", e);
        } catch (IOException | JSONException e) {
            throw new SsoException("SSO 请求或响应解析失败", e);
        }
    }

    private static Cookie transaction(String sid, String sso_tx_id, boolean secure, int seconds) {
        Cookie cookie = new Cookie("sso_tx_" + sid, sso_tx_id);
        cookie.setHttpOnly(true);
        cookie.setSecure(secure);
        cookie.setAttribute("SameSite", "Lax");
        cookie.setPath("/");
        cookie.setMaxAge(seconds);
        return cookie;
    }

    /** sid 只暴露事务 ID 的 8 位摘要，原值留在 HttpOnly Cookie 里，回调时重新摘要比对。 */
    private static String digest(String sso_tx_id) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(sso_tx_id.getBytes(UTF_8));
            return HexFormat.of().formatHex(digest, 0, 4);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
