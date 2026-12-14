package com.smartpark;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * SmartPark V4.2 Spring Boot Java 21 Modular Monolith entry point (SRS BE-01).
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class SmartParkApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartParkApplication.class, args);
    }
}
