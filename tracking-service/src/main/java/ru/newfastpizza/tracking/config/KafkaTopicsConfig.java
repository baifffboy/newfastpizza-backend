package ru.newfastpizza.tracking.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import ru.newfastpizza.common.event.KafkaTopics;

/** Топики, которые публикует tracking-service. */
@Configuration
public class KafkaTopicsConfig {

    @Bean
    public NewTopic driverAssignedTopic() {
        return TopicBuilder.name(KafkaTopics.DRIVER_ASSIGNED).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic driverReleasedTopic() {
        return TopicBuilder.name(KafkaTopics.DRIVER_RELEASED).partitions(3).replicas(1).build();
    }
}
