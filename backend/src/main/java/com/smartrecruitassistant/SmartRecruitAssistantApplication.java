package com.smartrecruitassistant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SmartRecruitAssistantApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartRecruitAssistantApplication.class, args);
    }
}
