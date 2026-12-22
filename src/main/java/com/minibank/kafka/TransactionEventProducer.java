package com.minibank.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.event.TransactionEvent;
import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Properties;

@Component
@Profile("!test")
public class TransactionEventProducer {

    private static final String TOPIC = "transaction-events";

    private final KafkaProducer<String, String> producer;
    private final ObjectMapper objectMapper;

    public TransactionEventProducer(
            @Value("${minibank.kafka.bootstrap-servers:localhost:9092}")
            String bootstrapServers,
            ObjectMapper objectMapper
    ) {
        this.objectMapper = objectMapper;
        Properties properties = new Properties();

        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        properties.put(ProducerConfig.ACKS_CONFIG, "0");
        properties.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, false);

        this.producer = new KafkaProducer<>(properties);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(TransactionEvent event) {
        try {
            String json = objectMapper.writeValueAsString(event);
            ProducerRecord<String, String> record = new ProducerRecord<>(
                    TOPIC,
                    event.eventId().toString(),
                    json
            );
            producer.send(record);

        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize transaction event", e);
        }
    }

    @PreDestroy
    public void close() {
        producer.close();
    }
}