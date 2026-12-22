package com.kenml.soloduo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SoloduoApplication {

    public static void main(String[] args) {
        SpringApplication.run(SoloduoApplication.class, args);
    }
}