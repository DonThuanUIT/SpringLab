package com.springlab.labs.rest;

import com.springlab.common.RequestTrace;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import static com.springlab.common.RequestTrace.Stage.HANDLER_SELECTED;

@Configuration(proxyBeanMethods = false)
@Profile("demo | seminar")
class RequestJourneyMvcConfiguration implements WebMvcConfigurer {
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                if (handler instanceof HandlerMethod method
                        && RequestJourneyController.class.isAssignableFrom(method.getBeanType())
                        && request.getAttribute(RequestTrace.ATTRIBUTE) instanceof RequestTrace trace) {
                    // MVC has selected the handler. It has not bound and validated its arguments yet.
                    trace.add(HANDLER_SELECTED);
                }
                return true;
            }
        });
    }
}
