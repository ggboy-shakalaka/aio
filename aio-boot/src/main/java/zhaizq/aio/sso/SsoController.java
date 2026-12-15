package zhaizq.aio.sso;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import zhaizq.aio.common.BusinessException;
import zhaizq.aio.common.annotation.Uncheck;
import zhaizq.aio.sso.entity.SsoProjectEntity;
import zhaizq.aio.sso.sdk.SsoClient;
import zhaizq.aio.sso.sdk.SsoUser;
import zhaizq.aio.system.controller.BaseController;
import zhaizq.aio.system.mapper.entity.SystemUser;
import zhaizq.aio.system.service.SystemLoginService;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.List;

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

    /**
     * 用户浏览器重定向来的
     */
    @GetMapping("/auth")
    public void auth(@RequestParam("appKey") String appKey, @RequestParam("sid") String sid,
                     @RequestParam("redirectUri") String redirect) throws IOException {
        SsoSessionUser sessionUser = service.getSessionUser();
        if (sessionUser == null) {
            response.sendRedirect(loginUrl +  "?appKey="
                    + URLEncoder.encode(appKey, UTF_8) + "&sid=" + URLEncoder.encode(sid, UTF_8)
                    + "&redirectUri=" + URLEncoder.encode(redirect, UTF_8));
            return;
        }

        SsoProjectEntity project = service.verifyAndGetProject(appKey);

        List<String> allowed = project.getRedirectUris();
        if (allowed == null || allowed.stream().noneMatch(redirect::startsWith)) {
            throw new BusinessException(403, "回调地址未授权");
        }

        String ticket = service.createTicket(project.getId(), sid, sessionUser.userid());

        String base = redirect.split("#", 2)[0];
        response.sendRedirect(base + (base.contains("?") ? "&" : "?") + "ticket=" + ticket
                + "&sid=" + URLEncoder.encode(sid, UTF_8) + redirect.substring(base.length()));
    }

    public record TicketRequest(String appKey, String appSecret, String ticket, String sid) {}

    /**
     * 第三方换票接口
     */
    @PostMapping("/checkTicket")
    public Result<SsoUser> checkTicket(@RequestBody TicketRequest request) {
        SsoProjectEntity project = service.verifyAndGetProject(request.appKey(), request.appSecret());
        SsoUser user = service.checkTicket(project.getId(), request.sid(), request.ticket());
        return new Result<>(200, user, null);
    }

    /**
     * 本地业务系统
     * 前端重定向获取票据
     */
    @RequestMapping("/biz/auth")
    public void auth2(@RequestParam("redirect") String redirect) {
        ssoClient.auth(redirect, response);
    }

    /**
     * 本地业务系统
     * 兑票登录接口
     */
    @RequestMapping("/biz/ticket")
    public Result<SystemUser> ticket2(@RequestParam("ticket") String ticket, @RequestParam("sid") String sid) {
        SsoUser ticket1 = ssoClient.ticket(ticket, sid, request, response);

        // 未映射时不能让浏览器把已有的业务会话误判为本次换票成功。
        if (!Long.valueOf(101L).equals(ticket1.getOpenId()))
            throw new BusinessException(403, "当前 SSO 账号未关联业务用户，演示账号需要 openId 101");
        SystemUser login = systemLoginService.login(1);
        return success(login);
    }
}
