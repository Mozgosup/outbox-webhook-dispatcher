package com.mozgosup.owd.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateSubscriptionRequest(
        @NotBlank
        String eventType,
        @NotBlank
        String callbackUrl,
        @NotBlank
        @Size(min = 8, max = 128)
        String secret
) {
}
