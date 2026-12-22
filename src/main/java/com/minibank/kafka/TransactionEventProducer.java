package com.minibank.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.event.TransactionEvent;
import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Properties;
import java.util.concurrent.ExecutionException;

@Component
@Profile("!test")
public class TransactionEventProducer {

    private static final Logger log =
            LoggerFactory.getLogger(TransactionEventProducer.class);

    private static final String TOPIC = "transaction-events";
    private static final String DLQ_TOPIC = "transaction-events-dlq";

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
        properties.put(ProducerConfig.ACKS_CONFIG, "all");
        properties.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);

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

            producer.send(record, (metadata, exception) -> {
                if (exception != null) {
                    log.error("Ошибка отправки события: eventId={}",
                            event.eventId(), exception);
                    return;
                }

                log.info("Событие отправлено: eventId={}, partition={}, offset={}",
                        event.eventId(), metadata.partition(), metadata.offset());
            });

        } catch (JsonProcessingException e) {
            log.error("Ошибка сериализации события: eventId={}",
                    event.eventId(), e);
        } catch (RuntimeException e) {
            log.error("Ошибка публикации события: eventId={}",
                    event.eventId(), e);
        }
    }

    public void sendToDlq(String key, String message) {
        ProducerRecord<String, String> record =
                new ProducerRecord<>(DLQ_TOPIC, key, message);

        try {
            producer.send(record).get();

            log.info("Сообщение отправлено в DLQ: topic={}, message={}",
                    DLQ_TOPIC, message);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("DLQ publication interrupted", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Failed to publish message to DLQ", e);
        }
    }

    @PreDestroy
    public void close() {
        producer.close();
    }
}