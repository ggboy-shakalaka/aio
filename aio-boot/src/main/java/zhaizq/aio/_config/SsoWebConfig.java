package zhaizq.aio._config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zhaizq.aio.sso.sdk.SsoClient;
import zhaizq.aio.sso.sdk.SsoConfig;

@Configuration
public class SsoWebConfig {
    @Bean
    public SsoClient ssoClient() {
        SsoConfig ssoConfig = new SsoConfig("http://127.0.0.1:8888", "demo-app", "demo-secret");
        return new SsoClient(ssoConfig);
    }
}
