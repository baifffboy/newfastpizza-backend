package ru.newfastpizza.tracking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cloud.openfeign.EnableFeignClients;

/** Точка входа tracking-service. */
@SpringBootApplication(scanBasePackages = {"ru.newfastpizza.tracking", "ru.newfastpizza.common"})
@ConfigurationPropertiesScan
@EnableFeignClients
public class TrackingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TrackingServiceApplication.class, args);
    }
}
