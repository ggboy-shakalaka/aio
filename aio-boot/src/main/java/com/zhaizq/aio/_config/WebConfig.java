package com.zhaizq.aio._config;

import com.zhaizq.aio._interceptor.LoginInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.lang.NonNull;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.*;

import java.util.List;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    // Spring 跨域处理器
    public void addCorsMappings(CorsRegistry registry) {
//        registry.addMapping("/**").maxAge(3600).allowedOrigins("*");
    }

    @Autowired
    private LoginInterceptor loginInterceptor;

    // Spring 拦截器
    public void addInterceptors(@NonNull InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor).addPathPatterns("/**");
    }

    // Spring 参数转换器
    public void addFormatters(@NonNull FormatterRegistry registry) {
//        registry.addConverterFactory(new EnumConverterFactory());
    }

    // Spring 视图控制器
    public void addViewControllers(@NonNull ViewControllerRegistry registry) {
//        registry.addRedirectViewController("/", "/web");
    }

    // Spring 静态资源映射
    public void addResourceHandlers(@NonNull ResourceHandlerRegistry registry) {
//        registry.addResourceHandler("/**").addResourceLocations("file:C:/Users/zhaizhuoqun/Desktop/dist/build/h5/");
    }

    // Spring 参数转换器
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new JsonParamResolver());
    }
}