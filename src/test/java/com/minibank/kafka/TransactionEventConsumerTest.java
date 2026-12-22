package com.minibank.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.event.TransactionEvent;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
@SuppressWarnings("rawtypes")
class TransactionEventConsumerTest {

    private static final String TOPIC = "transaction-events";
    private static final String BOOTSTRAP_SERVERS = "localhost:9092";
    private static final String INVALID_MESSAGE = "invalid-json-message";

    @Mock
    private TransactionEventProducer producer;

    private MockedConstruction<KafkaConsumer> mockedConsumer;
    private TransactionEventConsumer consumer;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockedConsumer = mockConstruction(KafkaConsumer.class);

        objectMapper = new ObjectMapper().findAndRegisterModules();

        consumer = new TransactionEventConsumer(BOOTSTRAP_SERVERS, objectMapper, producer);
    }

    @AfterEach
    void tearDown() {
        mockedConsumer.close();
    }

    @Test
    void shouldProcessValidEvent(CapturedOutput output) throws JsonProcessingException {

        TransactionEvent event = createEvent();
        String message = objectMapper.writeValueAsString(event);

        processMessage(message, 0);

        assertThat(output.getAll())
                .contains("Уведомление отправлено")
                .contains(event.eventId().toString());

        verifyNoInteractions(producer);
    }

    @Test
    void shouldIgnoreDuplicateEvent(CapturedOutput output) throws JsonProcessingException {

        TransactionEvent event = createEvent();
        String message = objectMapper.writeValueAsString(event);

        processMessage(message, 0);
        processMessage(message, 1);

        assertThat(output.getAll())
                .containsOnlyOnce("Уведомление отправлено")
                .contains("Дубликат события пропущен")
                .contains(event.eventId().toString());

        verifyNoInteractions(producer);
    }

    @Test
    void shouldSendInvalidMessageToDlq() {
        processMessage(INVALID_MESSAGE, 0);

        verify(producer).sendToDlq(null, INVALID_MESSAGE);
        verifyNoMoreInteractions(producer);
    }

    @Test
    void shouldSendEventWithoutEventIdToDlq() {
        String message = """
                {
                    "fromAccountId": 1,
                    "toAccountId": 2,
                    "amount": 500.00
                }
                """;

        processMessage(message, 0);

        verify(producer).sendToDlq(null, message);
        verifyNoMoreInteractions(producer);
    }

    @Test
    void shouldProcessValidEventAfterInvalidMessage(CapturedOutput output) throws JsonProcessingException {
        TransactionEvent event = createEvent();
        String message = objectMapper.writeValueAsString(event);

        processMessage(INVALID_MESSAGE, 0);
        processMessage(message, 1);

        verify(producer).sendToDlq(null, INVALID_MESSAGE);

        assertThat(output.getAll())
                .containsOnlyOnce("Уведомление отправлено")
                .contains(event.eventId().toString());
    }

    private TransactionEvent createEvent() {
        return new TransactionEvent(
                UUID.randomUUID(),
                1L,
                2L,
                new BigDecimal("500.00"),
                Instant.now()
        );
    }

    private void processMessage(String message, long offset) {
        ConsumerRecord<String, String> record = new ConsumerRecord<>(TOPIC, 0, offset, null, message);
        ReflectionTestUtils.invokeMethod(consumer, "processMessage", record);
    }
}