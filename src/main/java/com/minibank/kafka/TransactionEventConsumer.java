package com.minibank.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.event.TransactionEvent;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Properties;

@Component
@Profile("!test")
public class TransactionEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(TransactionEventConsumer.class);

    private static final String TOPIC = "transaction-events";
    private static final String GROUP_ID = "notification-service";

    private final KafkaConsumer<String, String> consumer;
    private final ObjectMapper objectMapper;

    private volatile boolean running = true;
    private Thread consumerThread;

    public TransactionEventConsumer(
            @Value("${minibank.kafka.bootstrap-servers:localhost:9092}")
            String bootstrapServers,
            ObjectMapper objectMapper
    ) {
        this.objectMapper = objectMapper;
        Properties properties = new Properties();

        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, GROUP_ID);
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        properties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

        this.consumer = new KafkaConsumer<>(properties);
    }

    @PostConstruct
    public void start() {
        consumerThread = new Thread(this::consume, "transaction-consumer");
        consumerThread.start();
    }

    private void consume() {
        try {
            consumer.subscribe(List.of(TOPIC));

            while (running) {
                ConsumerRecords<String, String> records =
                        consumer.poll(Duration.ofMillis(1000));

                for (ConsumerRecord<String, String> record : records) {
                    processMessage(record.value());
                }

                if (!records.isEmpty()) consumer.commitSync();
            }

        } catch (WakeupException e) {
            if (running) throw e;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to deserialize transaction event", e);
        } finally {
            consumer.close();
        }
    }

    private void processMessage(String message) throws JsonProcessingException {
        TransactionEvent event = objectMapper.readValue(message, TransactionEvent.class);

        log.info("Уведомление отправлено: eventId={}, amount={}", event.eventId(), event.amount());
    }

    @PreDestroy
    public void stop() {
        running = false;
        consumer.wakeup();
    }
}