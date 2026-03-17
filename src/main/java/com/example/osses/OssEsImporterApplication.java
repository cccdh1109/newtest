package com.example.osses;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class OssEsImporterApplication {

    public static void main(String[] args) {
        SpringApplication.run(OssEsImporterApplication.class, args);
    }
}
