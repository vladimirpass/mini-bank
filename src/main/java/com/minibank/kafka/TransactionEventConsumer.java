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
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

@Component
@Profile("!test")
public class TransactionEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(TransactionEventConsumer.class);

    private static final String TOPIC = "transaction-events";
    private static final String GROUP_ID = "notification-service";

    private final KafkaConsumer<String, String> consumer;
    private final TransactionEventProducer producer;
    private final ObjectMapper objectMapper;

    private final Set<UUID> processedEventIds = new HashSet<>();

    private volatile boolean running = true;
    private Thread consumerThread;

    public TransactionEventConsumer(
            @Value("${minibank.kafka.bootstrap-servers:localhost:9092}")
            String bootstrapServers,
            ObjectMapper objectMapper,
            TransactionEventProducer producer
    ) {
        this.objectMapper = objectMapper;
        this.producer = producer;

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
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(1000));
                for (ConsumerRecord<String, String> record : records) {
                    processMessage(record);
                }

                if (!records.isEmpty()) consumer.commitSync();
            }

        } catch (WakeupException e) {
            if (running) throw e;
        } finally {
            consumer.close();
        }
    }

    private void processMessage(ConsumerRecord<String, String> record) {
        try {
            TransactionEvent event = objectMapper.readValue(record.value(), TransactionEvent.class);
            if (event == null || event.eventId() == null) throw new IllegalArgumentException("Invalid transaction event");

            if (!processedEventIds.add(event.eventId())) {
                log.warn("Дубликат события пропущен: eventId={}", event.eventId());
                return;
            }
            log.info("Уведомление отправлено: eventId={}, amount={}", event.eventId(), event.amount());

        } catch (JsonProcessingException | IllegalArgumentException e) {
            log.warn("Получено некорректное сообщение: partition={}, offset={}, message={}", record.partition(), record.offset(), record.value());
            producer.sendToDlq(record.key(), record.value());
        }
    }

    @PreDestroy
    public void stop() {
        running = false;
        consumer.wakeup();
    }
}