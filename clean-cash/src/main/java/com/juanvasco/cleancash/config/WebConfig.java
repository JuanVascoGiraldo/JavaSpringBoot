package com.juanvasco.cleancash.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.filter.UrlHandlerFilter;

/** Web filters registered before Spring Security. */
@Configuration(proxyBeanMethods = false)
public class WebConfig {

    /**
     * The FastAPI routes were declared with and without a trailing slash ("/bills/", "/login").
     * This filter removes the trailing slash before anything else runs (security included),
     * so both forms reach the same endpoint and the frontend does not need changes.
     */
    @Bean
    FilterRegistrationBean<UrlHandlerFilter> trailingSlashFilter() {
        FilterRegistrationBean<UrlHandlerFilter> registration = new FilterRegistrationBean<>(
                UrlHandlerFilter.trailingSlashHandler("/**").wrapRequest().build());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
