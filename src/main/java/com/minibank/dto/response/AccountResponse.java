package com.minibank.dto.response;

import java.math.BigDecimal;

public record AccountResponse(
        Long id,
        Long clientId,
        String accountNumber,
        BigDecimal balance
) {}