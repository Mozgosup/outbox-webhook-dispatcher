package com.mozgosup.owd.service;

import com.mozgosup.owd.api.dto.CreateSubscriptionRequest;
import com.mozgosup.owd.api.dto.CreateSubscriptionResponse;
import com.mozgosup.owd.persistence.entity.Subscription;
import com.mozgosup.owd.persistence.repository.SubscriptionRepository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final JdbcTemplate jdbcTemplate;

    public SubscriptionService(SubscriptionRepository subscriptionRepository, JdbcTemplate jdbcTemplate) {
        this.subscriptionRepository = subscriptionRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public CreateResult createSubscription(CreateSubscriptionRequest request) {
        var now = OffsetDateTime.now(ZoneOffset.UTC);
        var inserted = jdbcTemplate.query("""
                INSERT INTO subscriptions (event_type, callback_url, secret, is_active, created_at, updated_at)
                VALUES (?, ?, ?, TRUE, ?, ?)
                ON CONFLICT (event_type, callback_url) DO NOTHING
                RETURNING id, event_type, callback_url, is_active, created_at
                """, (row, rowNum) -> new CreateSubscriptionResponse(
                row.getObject("id", UUID.class),
                row.getString("event_type"),
                row.getString("callback_url"),
                row.getBoolean("is_active"),
                row.getObject("created_at", OffsetDateTime.class).toInstant()
        ), request.eventType(), request.callbackUrl(), request.secret(), now, now);
        if (!inserted.isEmpty()) {
            return new CreateResult(inserted.getFirst(), true);
        }

        var existing = subscriptionRepository.findByEventTypeAndCallbackUrl(
                request.eventType(), request.callbackUrl()
        ).orElseThrow();
        return new CreateResult(toResponse(existing), false);
    }

    private CreateSubscriptionResponse toResponse(Subscription subscription) {
        return new CreateSubscriptionResponse(
                subscription.getId(),
                subscription.getEventType(),
                subscription.getCallbackUrl(),
                subscription.isActive(),
                subscription.getCreatedAt()
        );
    }

    public record CreateResult(CreateSubscriptionResponse response, boolean created) {
    }
}
