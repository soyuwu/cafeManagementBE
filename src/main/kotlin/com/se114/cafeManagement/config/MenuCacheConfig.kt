package com.se114.cafeManagement.config

import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.filter.ShallowEtagHeaderFilter

@Configuration
class MenuCacheConfig {
    @Bean
    fun menuEtagFilter() = FilterRegistrationBean(ShallowEtagHeaderFilter()).apply {
        addUrlPatterns("/api/menu", "/api/menu/*")
    }
}
