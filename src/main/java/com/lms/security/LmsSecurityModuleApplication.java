package com.lms.security;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class LmsSecurityModuleApplication {

    public static void main(String[] args) {
        SpringApplication.run(LmsSecurityModuleApplication.class, args);
    }
}
