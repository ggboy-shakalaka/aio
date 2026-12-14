package zhaizq.aio._config;

import org.apache.catalina.connector.Connector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.tomcat.TomcatWebServerFactory;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Configuration;

/**
 * 同一进程追加监听端口，便于 SSO 多端口联调：
 * aio.server.additional-ports=8889,8890（为空时不追加）。
 */
@Configuration
public class MultiPortConfig implements WebServerFactoryCustomizer<TomcatServletWebServerFactory> {

    @Value("${aio.server.additional-ports:8889,8890}")
    private String additionalPorts;

    @Override
    public void customize(TomcatServletWebServerFactory factory) {
        if (additionalPorts == null || additionalPorts.isBlank()) return;
        for (String item : additionalPorts.split(",")) {
            String text = item.trim();
            if (text.isEmpty()) continue;
            int port;
            try {
                port = Integer.parseInt(text);
            } catch (NumberFormatException e) {
                throw new IllegalStateException("aio.server.additional-ports 配置非法: " + text, e);
            }
            if (port < 1 || port > 65535) {
                throw new IllegalStateException("aio.server.additional-ports 端口越界: " + port);
            }
            Connector connector = new Connector(TomcatWebServerFactory.DEFAULT_PROTOCOL);
            connector.setPort(port);
            factory.addAdditionalConnectors(connector);
        }
    }
}
