package zhaizq.aio.sso.sdk;

import lombok.Getter;

@Getter
public final class SsoConfig {
    private final String serverUrl;
    private final String appKey;
    private final String appSecret;

    /** serverUrl 为认证服务根地址，不包含 /sso 或 /openapi/sso。 */
    public SsoConfig(String serverUrl, String appKey, String appSecret) {
        this.serverUrl = serverUrl.replaceFirst("/+$", "");
        this.appKey = appKey;
        this.appSecret = appSecret;
    }
}
