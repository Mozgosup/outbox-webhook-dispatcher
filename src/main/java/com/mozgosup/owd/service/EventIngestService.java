package com.mozgosup.owd.service;

import com.mozgosup.owd.api.dto.CreateEventRequest;
import com.mozgosup.owd.api.dto.CreateEventResponse;
import com.mozgosup.owd.domain.model.OutboxStatus;
import com.mozgosup.owd.persistence.entity.EventOutbox;
import com.mozgosup.owd.persistence.repository.EventOutboxRepository;
import java.time.Instant;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventIngestService {

    private final EventOutboxRepository eventOutboxRepository;

    public EventIngestService(EventOutboxRepository eventOutboxRepository) {
        this.eventOutboxRepository = eventOutboxRepository;
    }

    @Transactional
    public CreateResult createEvent(CreateEventRequest request) {
        var existing = eventOutboxRepository.findByEventId(request.eventId());
        if (existing.isPresent()) {
            return new CreateResult(toResponse(existing.get()), false);
        }

        Instant now = Instant.now();
        var eventOutbox = new EventOutbox();
        eventOutbox.setEventId(request.eventId());
        eventOutbox.setEventType(request.eventType());
        eventOutbox.setPayload(request.payload());
        eventOutbox.setStatus(OutboxStatus.NEW);
        eventOutbox.setPublishAttempts(0);
        eventOutbox.setAvailableAt(now);
        eventOutbox.setCreatedAt(now);

        try {
            var saved = eventOutboxRepository.save(eventOutbox);
            return new CreateResult(toResponse(saved), true);
        } catch (DataIntegrityViolationException ex) {
            var duplicate = eventOutboxRepository.findByEventId(request.eventId());
            if (duplicate.isPresent()) {
                return new CreateResult(toResponse(duplicate.get()), false);
            }
            throw ex;
        }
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
