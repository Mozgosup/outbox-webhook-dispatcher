package com.mozgosup.owd.api.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateEventRequest(
        @NotNull UUID eventId,
        @NotBlank String eventType,
        @NotNull JsonNode payload
) {
}
