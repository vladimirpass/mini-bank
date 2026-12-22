package com.minibank.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionEvent(
        UUID eventId,
        Long fromAccountId,
        Long toAccountId,
        BigDecimal amount,
        Instant timestamp
) {}