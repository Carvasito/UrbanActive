package com.alvarocarvajal.urbanactiveback;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class UrbanActiveBackApplication {

    public static void main(String[] args) {
        SpringApplication.run(UrbanActiveBackApplication.class, args);
    }
}