package vn.edu.hou.fit.doan.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import vn.edu.hou.fit.doan.quantri.SessionInterceptor;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final SessionInterceptor session;

    public WebConfig(SessionInterceptor session) { this.session = session; }

    @Override
    public void addInterceptors(InterceptorRegistry registry) { registry.addInterceptor(session).addPathPatterns("/api/**"); }
}
