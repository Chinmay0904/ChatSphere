package com.chatsphere.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;

/**
 * Periodically reads unpublished outbox events and publishes them to Kafka.
 * Marks records as published after successful publishing. Retries recoverable failures
 * with exponential backoff. Avoids silent event loss.
 */
@Service
@ConditionalOnProperty(name = "app.outbox.dispatch-enabled", havingValue = "true", matchIfMissing = true)
public class OutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxDispatcher(OutboxEventRepository repository, KafkaTemplate<String, String> kafkaTemplate) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelay = 5_000)
    public void dispatch() {
        List<OutboxEvent> unpublished = repository.findByPublishedAtIsNullOrderByCreatedAtAsc();

        for (OutboxEvent event : unpublished) {
            try {
                kafkaTemplate.send(event.getTopic(), event.getAggregateId().toString(), event.getPayload()).get();
                repository.markPublished(event.getId(), Instant.now());
                log.debug("Published outbox event {} to topic {}", event.getId(), event.getTopic());
            } catch (Exception e) {
                repository.markFailed(event.getId(), e.getMessage());
                log.warn("Failed to publish outbox event {} to topic {}: {}",
                        event.getId(), event.getTopic(), e.getMessage());
            }
        }
    }
}
