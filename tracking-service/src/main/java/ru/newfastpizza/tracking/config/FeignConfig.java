package ru.newfastpizza.tracking.config;

import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.newfastpizza.common.client.FeignErrorMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Преобразует HTTP-ошибки смежных сервисов в доменные исключения. */
@Configuration
public class FeignConfig {

    @Bean
    public ErrorDecoder feignErrorDecoder() {
        return (methodKey, response) -> {
            String body = null;
            try {
                if (response.body() != null) {
                    body = new String(response.body().asInputStream().readAllBytes(), StandardCharsets.UTF_8);
                }
            } catch (IOException ignored) {
                // тело ответа не обязательно
            }
            int hash = methodKey.indexOf('#');
            String service = hash > 0 ? methodKey.substring(0, hash) : methodKey;
            return FeignErrorMapper.map(service, response.status(), body);
        };
    }
}
