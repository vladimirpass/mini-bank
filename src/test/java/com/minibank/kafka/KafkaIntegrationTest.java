package com.minibank.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.event.TransactionEvent;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
class KafkaIntegrationTest {

    private static final String TOPIC = "transaction-events";
    private static final String DLQ_TOPIC = "transaction-events-dlq";

    @Container
    private static final KafkaContainer kafka = new KafkaContainer("apache/kafka:4.1.2");

    private TransactionEventProducer producer;
    private TransactionEventConsumer consumer;

    @BeforeEach
    void setUp() throws Exception {
        String bootstrapServers = kafka.getBootstrapServers();

        try (Admin admin = Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers))) {
            admin.createTopics(List.of(
                    new NewTopic(TOPIC, 1, (short) 1),
                    new NewTopic(DLQ_TOPIC, 1, (short) 1)
            )).all().get(15, TimeUnit.SECONDS);
        }

        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

        producer = new TransactionEventProducer(bootstrapServers, objectMapper);
        consumer = new TransactionEventConsumer(bootstrapServers, objectMapper, producer);

        consumer.start();
    }

    @AfterEach
    void tearDown() {
        if (consumer != null) consumer.stop();
        if (producer != null) producer.close();
    }

    @Test
    void shouldIgnoreDuplicatesAndContinueAfterInvalidMessage(CapturedOutput output) throws Exception {
        TransactionEvent event = new TransactionEvent(
                UUID.randomUUID(),
                1L,
                2L,
                new BigDecimal("500.00"),
                Instant.now()
        );

        producer.send(event);
        producer.send(event);

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            assertThat(output.getAll())
                    .containsOnlyOnce(
                            "Уведомление отправлено: eventId=" + event.eventId()
                    )
                    .contains(
                            "Дубликат события пропущен: eventId=" + event.eventId()
                    );
        });

        String invalidMessage = "invalid-json-message";

        sendInvalidMessage(invalidMessage);

        assertThat(readDlqMessage()).isEqualTo(invalidMessage);

        TransactionEvent nextEvent = new TransactionEvent(
                UUID.randomUUID(),
                1L,
                2L,
                new BigDecimal("750.00"),
                Instant.now()
        );

        producer.send(nextEvent);

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            assertThat(output.getAll()).containsOnlyOnce(
                            "Уведомление отправлено: eventId=" + nextEvent.eventId()
                    );
        });
    }

    private void sendInvalidMessage(String message) throws Exception {
        Properties properties = new Properties();

        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                kafka.getBootstrapServers());
        properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG,
                StringSerializer.class);
        properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG,
                StringSerializer.class);

        try (KafkaProducer<String, String> testProducer = new KafkaProducer<>(properties)) {
            testProducer.send(new ProducerRecord<>(TOPIC, message))
                    .get(15, TimeUnit.SECONDS);
        }
    }

    private String readDlqMessage() {
        Properties properties = new Properties();

        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                kafka.getBootstrapServers());
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class);
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class);
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        properties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

        try (KafkaConsumer<String, String> dlqConsumer =
                     new KafkaConsumer<>(properties)) {

            TopicPartition partition = new TopicPartition(DLQ_TOPIC, 0);

            dlqConsumer.assign(List.of(partition));
            dlqConsumer.seekToBeginning(List.of(partition));

            long deadline = System.nanoTime()
                    + Duration.ofSeconds(30).toNanos();

            while (System.nanoTime() < deadline) {
                var records = dlqConsumer.poll(Duration.ofMillis(500));
                if (!records.isEmpty()) return records.iterator().next().value();

            }
            throw new AssertionError("Сообщение не найдено в DLQ");
        }
    }
}