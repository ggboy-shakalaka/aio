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
    private String username;
    private String nickname;
}
