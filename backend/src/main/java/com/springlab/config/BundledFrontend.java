package com.springlab.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Controller
@Profile("bundled")
class BundledFrontend implements WebMvcConfigurer {
    private final Resource index;

    BundledFrontend(@Value("classpath:/springlab-ui/index.html") Resource index, Environment environment) {
        if (!environment.matchesProfiles("seminar") || !index.isReadable()) {
            throw new IllegalStateException("The bundled profile requires seminar and a JAR built with -Pbundle-ui");
        }
        this.index = index;
    }

    // Keep API, Actuator and asset errors out of SPA routing.
    @GetMapping({"/", "/index.html", "/labs/rest", "/labs/transaction", "/labs/jpa"})
    ResponseEntity<Resource> shell() {
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML)
                .cacheControl(CacheControl.noCache()).body(index);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/assets/**").addResourceLocations("classpath:/springlab-ui/assets/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
    }
}
