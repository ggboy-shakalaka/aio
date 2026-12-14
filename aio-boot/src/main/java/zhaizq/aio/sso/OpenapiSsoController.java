package zhaizq.aio.sso;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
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

    public record TicketRequest(String appKey, String appSecret, String ticket, String sid) {}

    @PostMapping("/ticket")
    public Result<SsoUser> ticket(@RequestBody TicketRequest request) {
        SsoUser user = ssoService.checkTicket(request.appKey(), request.appSecret(), request.ticket(), request.sid());
        return new Result<>(200, user, null);
    }
}
