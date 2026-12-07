package ru.newfastpizza.cart.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import ru.newfastpizza.common.event.KafkaTopics;

/** Топики, которые публикует cart-service (создаются при старте, если их нет). */
@Configuration
public class KafkaTopicsConfig {

    @Bean
    public NewTopic orderConfirmedTopic() {
        return TopicBuilder.name(KafkaTopics.ORDER_CONFIRMED).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic orderCancelledTopic() {
        return TopicBuilder.name(KafkaTopics.ORDER_CANCELLED).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic orderAdminClosedTopic() {
        return TopicBuilder.name(KafkaTopics.ORDER_ADMIN_CLOSED).partitions(3).replicas(1).build();
    }
}
