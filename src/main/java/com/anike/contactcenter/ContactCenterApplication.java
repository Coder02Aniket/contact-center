package com.anike.contactcenter;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ContactCenterApplication {

    public static void main(String[] args) {
        SpringApplication.run(ContactCenterApplication.class, args);
    }
}
