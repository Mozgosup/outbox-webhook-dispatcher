package com.mozgosup.owd.persistence.repository;

import com.mozgosup.owd.persistence.entity.EventOutbox;
import com.mozgosup.owd.domain.model.OutboxStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventOutboxRepository extends JpaRepository<EventOutbox, UUID> {

    Optional<EventOutbox> findByEventId(UUID eventId);

    List<EventOutbox> findTop100ByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
            OutboxStatus status,
            Instant availableAt
    );
}
