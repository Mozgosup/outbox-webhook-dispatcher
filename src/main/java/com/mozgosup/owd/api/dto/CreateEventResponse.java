package com.mozgosup.owd.api.dto;

import com.mozgosup.owd.domain.model.OutboxStatus;

import java.util.UUID;

public record CreateEventResponse(
        UUID outboxId,
        UUID eventId,
        OutboxStatus status
) {
}
