package com.minibank.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.event.TransactionEvent;
import org.apache.kafka.clients.producer.Callback;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
@SuppressWarnings({"rawtypes", "unchecked"})
class TransactionEventProducerTest {

    private static final String BOOTSTRAP_SERVERS = "localhost:9092";
    private static final String TOPIC = "transaction-events";
    private static final String DLQ_TOPIC = "transaction-events-dlq";
    private static final String INVALID_MESSAGE = "invalid-json-message";

    @Mock
    private ObjectMapper objectMapper;

    @Captor
    private ArgumentCaptor<ProducerRecord<String, String>> recordCaptor;

    @Captor
    private ArgumentCaptor<Callback> callbackCaptor;

    private MockedConstruction<KafkaProducer> mockedProducer;
    private KafkaProducer<String, String> kafkaProducer;
    private TransactionEventProducer producer;
    private TransactionEvent event;

    @BeforeEach
    void setUp() {
        mockedProducer = mockConstruction(KafkaProducer.class);

        producer = new TransactionEventProducer(BOOTSTRAP_SERVERS, objectMapper);

        kafkaProducer = mockedProducer.constructed().get(0);

        event = new TransactionEvent(
                UUID.randomUUID(),
                1L,
                2L,
                new BigDecimal("500.00"),
                Instant.now()
        );
    }

    @AfterEach
    void tearDown() {
        producer.close();
        mockedProducer.close();
    }

    @Test
    void shouldSendTransactionEventSuccessfully()
            throws JsonProcessingException {

        String json = "{\"eventId\":\"" + event.eventId() + "\"}";

        when(objectMapper.writeValueAsString(event)).thenReturn(json);

        producer.send(event);

        verify(kafkaProducer).send(recordCaptor.capture(), any(Callback.class));

        ProducerRecord<String, String> record = recordCaptor.getValue();

        assertThat(record.topic()).isEqualTo(TOPIC);
        assertThat(record.key()).isEqualTo(event.eventId().toString());
        assertThat(record.value()).isEqualTo(json);
    }

    @Test
    void shouldNotSendEventWhenSerializationFails(CapturedOutput output) throws JsonProcessingException {
        when(objectMapper.writeValueAsString(event)).thenThrow(new JsonProcessingException("Serialization failed") {});

        producer.send(event);

        verifyNoInteractions(kafkaProducer);

        assertThat(output.getAll())
                .contains("Ошибка сериализации события")
                .contains(event.eventId().toString());
    }

    @Test
    void shouldLogErrorWhenKafkaSendFails(CapturedOutput output) throws JsonProcessingException {
        when(objectMapper.writeValueAsString(event)).thenReturn("{}");

        producer.send(event);

        verify(kafkaProducer).send(any(ProducerRecord.class), callbackCaptor.capture());

        callbackCaptor.getValue().onCompletion(null, new RuntimeException("Kafka unavailable"));

        assertThat(output.getAll())
                .contains("Ошибка отправки события")
                .contains(event.eventId().toString());
    }

    @Test
    void shouldLogSuccessfulPublication(CapturedOutput output)
            throws JsonProcessingException {

        when(objectMapper.writeValueAsString(event)).thenReturn("{}");

        RecordMetadata metadata = mock(RecordMetadata.class);

        when(metadata.partition()).thenReturn(0);
        when(metadata.offset()).thenReturn(10L);

        producer.send(event);

        verify(kafkaProducer).send(any(ProducerRecord.class), callbackCaptor.capture());

        callbackCaptor.getValue().onCompletion(metadata, null);

        assertThat(output.getAll())
                .contains("Событие отправлено")
                .contains(event.eventId().toString())
                .contains("partition=0")
                .contains("offset=10");
    }

    @Test
    void shouldSendInvalidMessageToDlq() {
        String key = "test-key";

        when(kafkaProducer.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(mock(RecordMetadata.class)));

        producer.sendToDlq(key, INVALID_MESSAGE);

        verify(kafkaProducer).send(recordCaptor.capture());

        ProducerRecord<String, String> record = recordCaptor.getValue();

        assertThat(record.topic()).isEqualTo(DLQ_TOPIC);
        assertThat(record.key()).isEqualTo(key);
        assertThat(record.value()).isEqualTo(INVALID_MESSAGE);
    }

    @Test
    void shouldThrowExceptionWhenDlqPublicationFails() {
        when(kafkaProducer.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("Kafka unavailable")));

        assertThatThrownBy(() ->
                producer.sendToDlq(null, INVALID_MESSAGE)).isInstanceOf(IllegalStateException.class)
                .hasMessage("Failed to publish message to DLQ");
    }
}