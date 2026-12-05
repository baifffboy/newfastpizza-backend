package ru.newfastpizza.cart;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/** Точка входа cart-service. */
@SpringBootApplication(scanBasePackages = {"ru.newfastpizza.cart", "ru.newfastpizza.common"})
@EnableFeignClients
public class CartServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CartServiceApplication.class, args);
    }
}
