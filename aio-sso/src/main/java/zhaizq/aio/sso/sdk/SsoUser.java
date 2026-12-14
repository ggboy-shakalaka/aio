package zhaizq.aio.sso.sdk;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SsoUser {
    private Long openId;
    private String nickname;
    /** 供接入服务调用 check 和 logout，勿直接返回浏览器。 */
    private String token;
}
