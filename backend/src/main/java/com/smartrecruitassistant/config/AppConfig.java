package com.smartrecruitassistant.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({MatchingProperties.class, LlmProperties.class, MailProperties.class})
public class AppConfig {
}
