package zhaizq.aio.query;

import com.github.pagehelper.PageInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Properties;

@Configuration(proxyBeanMethods = false)
class MybatisPaginationConfig {
    @Bean
    PageInterceptor pageInterceptor() {
        Properties properties = new Properties();
        properties.setProperty("helperDialect", "mysql");
        PageInterceptor interceptor = new PageInterceptor();
        interceptor.setProperties(properties);
        return interceptor;
    }
}
