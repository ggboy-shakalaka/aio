package zhaizq.aio.sso;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import zhaizq.aio.common.BusinessException;
import zhaizq.aio.common.annotation.Uncheck;
import zhaizq.aio.sso.entity.SsoProjectEntity;
import zhaizq.aio.sso.entity.SsoUserEntity;
import zhaizq.aio.sso.sdk.SsoClient;
import zhaizq.aio.sso.sdk.SsoUser;
import zhaizq.aio.system.controller.BaseController;
import zhaizq.aio.system.service.SystemLoginService;

import java.io.IOException;
import java.net.URLEncoder;

import static java.nio.charset.StandardCharsets.UTF_8;

@RestController
@RequestMapping("/sso")
@Uncheck(verify = false)
@RequiredArgsConstructor
public class SsoController extends BaseController {
    public static final String SESSION_COOKIE = "AIO_SSO";
    private final SsoService service;
    private final SsoClient ssoClient;
    private final SystemLoginService systemLoginService;

    @Value("${aio.sso.login-url:http://127.0.0.1:8890/}")
    private String loginUrl;

    public record Login(String username, String password) {
        @Override
        public String toString() {
            return "Login[REDACTED]";
        }
    }

    @RequestMapping("/login")
    public Result<Void> login(@RequestBody Login login) {
        service.login(login.username(), login.password(), request, response);
        return new Result<>(200, null, null);
    }

    @RequestMapping("/logout")
    public void logout(@RequestParam(value = "redirect", required = false) String redirect) throws IOException {
        service.logout(request, response);
        // Demo 里业务服务与 SSO 同进程，直接访问 /sso/logout 时一并退出本地业务会话。
        // 真实部署业务会话由业务服务自己清理，SSO 不主动通知。
        systemLoginService.logout();
        response.setHeader("Cache-Control", "no-store");
        response.sendRedirect(redirect != null && !redirect.isBlank() ? redirect : landing());
    }

    /** 未指定回跳地址时回到登录页并标记已退出，未配置登录页也能直接访问 /sso/logout。 */
    private String landing() {
        String base = loginUrl.isBlank() ? "/sso-login.html" : loginUrl;
        return base + (base.contains("?") ? "&" : "?") + "logout=1";
    }

    // 业务系统认证
    @RequestMapping("/bs/auth")
    public void auth2(@RequestParam("redirect") String redirect) {
        ssoClient.auth(redirect, response);
    }

    // 业务系统登录
    @RequestMapping("/bs/ticket")
    public Result<Void> ticket2(@RequestParam("ticket") String ticket, @RequestParam("sid") String sid) {
        SsoUser ticket1 = ssoClient.ticket(ticket, sid, request, response);

        if (ticket1.getOpenId() == 101L)
            systemLoginService.login(1);

        return success();
    }

    // sso 的 auth
    @GetMapping("/auth")
    public void auth(@RequestParam("appKey") String appKey, @RequestParam("redirectUri") String redirectUri,
                     @RequestParam("sid") String sid) {
        // 1. get sso login user
        SsoService.LoginUser loginUser = service.getLoginUser(request);
        // 2. verify project user login
        SsoProjectEntity project = service.enabledProject(appKey);
        SsoUserEntity user = loginUser == null ? null : service.currentUser(loginUser.token());
        if (user != null) service.allowedLink(user.getId(), project);
        // 3. check project redirectUri
        service.verifyRedirectUri(project, redirectUri);
        // 4. 生成 ticket
        String location = null;
        if (user != null) {
            String ticket = service.createTicket(project.getId(), sid, loginUser);
            String base = redirectUri.split("#", 2)[0];
            String fragment = redirectUri.substring(base.length());
            location = base + (base.contains("?") ? "&" : "?") + "ticket=" + ticket
                    + "&sid=" + URLEncoder.encode(sid, UTF_8) + fragment;
        }
        // 5. 返回：未登录先去登录页，登录后回到原授权地址；已登录时重定向到业务系统
        if (location == null) {
            if (loginUrl.isBlank()) throw new BusinessException(401, "请先登录 SSO");
            // 登录页登录完成后，携带参数重定向到/sso/auth
            location = loginUrl + "?appKey="
                    + URLEncoder.encode(appKey, UTF_8) + "&sid=" + URLEncoder.encode(sid, UTF_8)
                    + "&redirectUri=" + URLEncoder.encode(redirectUri, UTF_8);
        }
        response.setStatus(HttpServletResponse.SC_FOUND);
        response.setHeader("Location", location);
    }
}
