package com.example.demo.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Serve QR code images from the qrcodes folder
        String qrcodesPath = System.getProperty("user.dir") + File.separator + "qrcodes" + File.separator;
        registry.addResourceHandler("/qrcodes/**")
                .addResourceLocations("file:" + qrcodesPath);
        
        // Serve employee images from the employee-images folder
        String employeeImagesPath = System.getProperty("user.dir") + File.separator + "employee-images" + File.separator;
        registry.addResourceHandler("/employee-images/**")
                .addResourceLocations("file:" + employeeImagesPath);
    }
}

