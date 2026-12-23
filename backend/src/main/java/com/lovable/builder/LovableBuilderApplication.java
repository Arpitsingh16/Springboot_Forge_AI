package com.lovable.builder;

import com.lovable.builder.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class LovableBuilderApplication {

    public static void main(String[] args) {
        SpringApplication.run(LovableBuilderApplication.class, args);
    }
}
