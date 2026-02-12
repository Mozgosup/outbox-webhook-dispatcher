package com.mozgosup.owd.persistence.repository;

import com.mozgosup.owd.persistence.entity.Delivery;
import com.mozgosup.owd.domain.model.DeliveryStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryRepository extends JpaRepository<Delivery, UUID> {

    Optional<Delivery> findByEventOutbox_IdAndSubscription_Id(UUID eventOutboxId, UUID subscriptionId);

    List<Delivery> findTop200ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(
            DeliveryStatus status,
            Instant nextAttemptAt
    );

    List<Delivery> findByEventOutbox_Id(UUID eventOutboxId);
}
