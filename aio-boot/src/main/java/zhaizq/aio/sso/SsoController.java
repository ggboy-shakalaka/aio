package zhaizq.aio.sso;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import zhaizq.aio.common.BusinessException;
import zhaizq.aio.common.annotation.Uncheck;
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
    private final SsoService service;
    private final SsoClient ssoClient;
    private final SystemLoginService systemLoginService;

    @Value("${aio.sso.login-url:/sso-login.html}")
    private String loginUrl;

    public record Login(String username, String password) {}

    @RequestMapping("/login")
    public Result<Void> login(@RequestBody Login login) {
        service.login(login.username(), login.password());
        return new Result<>(200, null, null);
    }

    @RequestMapping("/logout")
    public void logout(@RequestParam(value = "redirect", required = false) String redirect) throws IOException {
        service.logout();
        response.setHeader("Cache-Control", "no-store");
        response.sendRedirect(redirect != null && !redirect.isBlank() ? redirect : landing());
    }

    /** 未指定回跳地址时回到登录页并标记已退出，未配置登录页也能直接访问 /sso/logout。 */
    private String landing() {
        String base = loginUrl.isBlank() ? "/sso-login.html" : loginUrl;
        return base + (base.contains("?") ? "&" : "?") + "logout=1";
    }

    @GetMapping("/auth")
    public void auth(@RequestParam("appKey") String appKey, @RequestParam("redirectUri") String redirectUri,
                     @RequestParam("sid") String sid) throws IOException {
        String ticket = service.auth(appKey, sid, redirectUri);
        if (ticket == null) {
            if (loginUrl.isBlank()) throw new BusinessException(401, "请先登录 SSO");
            response.sendRedirect(loginUrl + (loginUrl.contains("?") ? "&" : "?") + "appKey="
                    + URLEncoder.encode(appKey, UTF_8) + "&sid=" + URLEncoder.encode(sid, UTF_8)
                    + "&redirectUri=" + URLEncoder.encode(redirectUri, UTF_8));
            return;
        }
        String base = redirectUri.split("#", 2)[0];
        response.sendRedirect(base + (base.contains("?") ? "&" : "?") + "ticket=" + ticket
                + "&sid=" + URLEncoder.encode(sid, UTF_8) + redirectUri.substring(base.length()));
    }

    public record TicketRequest(String appKey, String appSecret, String ticket, String sid) {}

    @PostMapping("/checkTicket")
    public Result<SsoUser> checkTicket(@RequestBody TicketRequest request) {
        SsoUser user = service.checkTicket(request.appKey(), request.appSecret(), request.ticket(), request.sid());
        return new Result<>(200, user, null);
    }

    // 业务系统认证
    @RequestMapping("/biz/auth")
    public void auth2(@RequestParam("redirect") String redirect) {
        ssoClient.auth(redirect, response);
    }

    // 业务系统登录
    @RequestMapping("/biz/ticket")
    public Result<Void> ticket2(@RequestParam("ticket") String ticket, @RequestParam("sid") String sid) {
        SsoUser ticket1 = ssoClient.ticket(ticket, sid, request, response);

        // 未映射时不能让浏览器把已有的业务会话误判为本次换票成功。
        if (!Long.valueOf(101L).equals(ticket1.getOpenId()))
            throw new BusinessException(403, "当前 SSO 账号未关联业务用户，演示账号需要 openId 101");
        systemLoginService.login(1);
        return success();
    }
}
