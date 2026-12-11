package com.juanvasco.workattendance;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the WorkAttendance API (Spring Boot).
 * See docs/arquitectura.md for the layers and the request flow.
 */
@SpringBootApplication
public class WorkAttendanceApplication {

    public static void main(String[] args) {
        SpringApplication.run(WorkAttendanceApplication.class, args);
    }
}
