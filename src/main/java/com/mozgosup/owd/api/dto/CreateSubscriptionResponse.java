package com.mozgosup.owd.api.dto;

import java.time.Instant;
import java.util.UUID;

public record CreateSubscriptionResponse(
        UUID id,
        String eventType,
        String callbackUrl,
        boolean active,
        Instant createdAt
) {
}
