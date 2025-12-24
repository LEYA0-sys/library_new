package com.library.subscription.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
public class UploadResourceConfig implements WebMvcConfigurer {
    private static final Logger logger = LoggerFactory.getLogger(UploadResourceConfig.class);

    @Value("${upload.path}")
    private String uploadPath;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        try {
            String userDir = System.getProperty("user.dir");

            Path configured = Paths.get(uploadPath);
            Path resourcePath;
            if (configured.isAbsolute()) {
                resourcePath = configured;
            } else {
                resourcePath = Paths.get(userDir).resolve(configured);
            }

            String location = "file:" + resourcePath.toAbsolutePath().toString() + "/";
            registry.addResourceHandler("/api/upload/files/**").addResourceLocations(location);
            logger.info("Mapped /api/upload/files/** to: {} (configured upload.path={})", location, uploadPath);
        } catch (Exception e) {
            logger.error("upload resource mapping failed", e);
        }
    }
}
