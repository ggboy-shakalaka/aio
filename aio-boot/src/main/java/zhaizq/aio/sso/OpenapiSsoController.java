package zhaizq.aio.sso;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import zhaizq.aio.common.annotation.Uncheck;
import zhaizq.aio.sso.sdk.SsoUser;
import zhaizq.aio.system.controller.BaseController.Result;

@RestController
@RequestMapping(value = "/openapi/sso", consumes = MediaType.APPLICATION_JSON_VALUE)
@Uncheck(verify = false)
@RequiredArgsConstructor
public class OpenapiSsoController {
    private final SsoService ssoService;

    public record CheckRequest(String appKey, String appSecret, Long openId, String token) {}
    public record TicketRequest(String appKey, String appSecret, String ticket, String sid) {}
    public record LogoutRequest(String appKey, String appSecret, String token) {}

    @PostMapping("/check")
    public Result<Boolean> check(@RequestBody CheckRequest request) {
        boolean valid = ssoService.check(request.appKey(), request.appSecret(), request.openId(), request.token());
        return new Result<>(200, valid, null);
    }

    @PostMapping("/ticket")
    public Result<SsoUser> ticket(@RequestBody TicketRequest request) {
        SsoUser user = ssoService.ticket(request.appKey(), request.appSecret(), request.ticket(), request.sid());
        return new Result<>(200, user, null);
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestBody LogoutRequest request) {
        ssoService.logout(request.appKey(), request.appSecret(), request.token());
        return new Result<>(200, null, null);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> invalidRequest() {
        return new Result<>(400, null, "SSO 请求参数错误");
    }
}
