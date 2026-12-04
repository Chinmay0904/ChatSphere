package com.chatsphere;

import static org.assertj.core.api.Assertions.assertThat;

import com.chatsphere.event.OutboxDispatcher;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Boots the API exactly the way the hosted demo does: {@code prod} profile, real Postgres, no
 * Kafka broker.
 *
 * <p>Guards against two regressions that only show up in the container:
 * <ul>
 *   <li>Kafka listeners starting (and retrying a missing broker forever) because a custom
 *       container factory ignored {@code spring.kafka.listener.auto-startup};</li>
 *   <li>attachment storage not being creatable/writable by the runtime user.</li>
 * </ul>
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.kafka.listener.auto-startup=false",
                "app.outbox.dispatch-enabled=false",
                // No broker and no Redis in this test: both must stay lazy so the app still boots.
                "spring.data.redis.host=localhost",
                "spring.data.redis.port=6379"
        })
@org.springframework.test.context.ActiveProfiles("prod")
class ProdProfileStartupIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private ApplicationContext context;

    @Autowired
    private Environment environment;

    @Autowired
    private KafkaListenerEndpointRegistry kafkaListenerEndpointRegistry;

    @Test
    void bootsWithTheProdProfileAndNoKafkaConsumersRunning() {
        assertThat(environment.getActiveProfiles()).contains("prod");
        assertThat(environment.getProperty("server.servlet.session.cookie.secure", Boolean.class)).isTrue();

        List<MessageListenerContainer> containers =
                List.copyOf(kafkaListenerEndpointRegistry.getAllListenerContainers());
        assertThat(containers).isNotEmpty();
        assertThat(containers).allSatisfy(container ->
                assertThat(container.isRunning())
                        .as("Kafka listener %s must stay stopped without a broker", container)
                        .isFalse());

        assertThat(context.getBeanNamesForType(OutboxDispatcher.class))
                .as("the outbox dispatcher must not be created when dispatch is disabled")
                .isEmpty();
    }

    @Test
    void attachmentStorageDirectoryIsCreatedAndWritable() throws IOException {
        Path storage = Path.of("attachments").toAbsolutePath().normalize();

        assertThat(storage).isDirectory();
        assertThat(Files.isWritable(storage)).isTrue();

        Path probe = Files.createTempFile(storage, "startup-probe", ".tmp");
        try {
            Files.writeString(probe, "ok");
            assertThat(Files.readString(probe)).isEqualTo("ok");
        } finally {
            Files.deleteIfExists(probe);
        }
    }
}
