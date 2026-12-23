package com.mozgosup.owd.service;

import com.mozgosup.owd.api.dto.CreateEventRequest;
import com.mozgosup.owd.api.dto.CreateEventResponse;
import com.mozgosup.owd.domain.model.OutboxStatus;
import com.mozgosup.owd.persistence.entity.EventOutbox;
import com.mozgosup.owd.persistence.repository.EventOutboxRepository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventIngestService {

    private final EventOutboxRepository eventOutboxRepository;
    private final JdbcTemplate jdbcTemplate;

    public EventIngestService(EventOutboxRepository eventOutboxRepository, JdbcTemplate jdbcTemplate) {
        this.eventOutboxRepository = eventOutboxRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public CreateResult createEvent(CreateEventRequest request) {
        var now = OffsetDateTime.now(ZoneOffset.UTC);
        var inserted = jdbcTemplate.query("""
                INSERT INTO events_outbox (event_id, event_type, payload, status, publish_attempts, available_at, created_at)
                VALUES (?, ?, CAST(? AS jsonb), ?, 0, ?, ?)
                ON CONFLICT (event_id) DO NOTHING
                RETURNING id, event_id, status
                """, (row, rowNum) -> new CreateEventResponse(
                row.getObject("id", UUID.class),
                row.getObject("event_id", UUID.class),
                OutboxStatus.valueOf(row.getString("status"))
        ), request.eventId(), request.eventType(), request.payload().toString(), OutboxStatus.NEW.name(), now, now);
        if (!inserted.isEmpty()) {
            return new CreateResult(inserted.getFirst(), true);
        }

        // A separate statement gets a fresh snapshot at READ COMMITTED.
        var existing = eventOutboxRepository.findByEventId(request.eventId()).orElseThrow();
        return new CreateResult(toResponse(existing), false);
    }

    private CreateEventResponse toResponse(EventOutbox eventOutbox) {
        return new CreateEventResponse(
                eventOutbox.getId(),
                eventOutbox.getEventId(),
                eventOutbox.getStatus()
        );
    }

    public record CreateResult(CreateEventResponse response, boolean created) {
    }
}
