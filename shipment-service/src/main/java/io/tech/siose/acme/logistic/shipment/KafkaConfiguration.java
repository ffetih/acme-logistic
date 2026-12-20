package io.tech.siose.acme.logistic.shipment;

import io.tech.siose.acme.logistic.shipment.order.InvalidOrderMessageException;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * What happens when a message can't be handled.
 *
 * <ul>
 *   <li>A message that can never work (not JSON, a field missing) goes straight to the dead-letter
 *       topic: retrying it would only block the partition.
 *   <li>Anything else (the database is briefly away, …) is retried twice, a second apart, and then
 *       goes to the dead-letter topic too.
 * </ul>
 *
 * Either way the consumer moves on to the next message, and the failed one is kept, with the
 * exception in its headers, for a person to look at. Spring Boot attaches this error handler to the
 * {@code @KafkaListener} containers automatically.
 */
@Configuration
class KafkaConfiguration {

    /** Owned by this service: one dead-letter topic per consumer, not per producer. */
    static final String DEAD_LETTER_TOPIC = "shipment-service.dlt";

    @Bean
    NewTopic deadLetterTopic() {
        return TopicBuilder.name(DEAD_LETTER_TOPIC).partitions(1).replicas(1).build();
    }

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<?, ?> template) {
        // Partition -1: let Kafka choose; the dead-letter topic has one partition anyway.
        DeadLetterPublishingRecoverer toDeadLetters = new DeadLetterPublishingRecoverer(
                template, (record, exception) -> new TopicPartition(DEAD_LETTER_TOPIC, -1));
        DefaultErrorHandler handler = new DefaultErrorHandler(toDeadLetters, new FixedBackOff(1_000L, 2L));
        handler.addNotRetryableExceptions(InvalidOrderMessageException.class);
        return handler;
    }
}
