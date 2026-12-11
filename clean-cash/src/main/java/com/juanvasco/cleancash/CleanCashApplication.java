package com.juanvasco.cleancash;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the CleanCash API (Spring Boot).
 * See docs/arquitectura.md for the layers and the request flow.
 */
@SpringBootApplication
public class CleanCashApplication {

    public static void main(String[] args) {
        SpringApplication.run(CleanCashApplication.class, args);
    }
}
