package com.checkats;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CheckAtsApplication {

    public static void main(String[] args) {
        SpringApplication.run(CheckAtsApplication.class, args);
    }
}
