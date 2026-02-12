package com.mozgosup.owd.persistence.repository;

import com.mozgosup.owd.persistence.entity.Subscription;
import java.util.Optional;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    List<Subscription> findByEventTypeAndActiveTrue(String eventType);

    Optional<Subscription> findByEventTypeAndCallbackUrl(String eventType, String callbackUrl);
}
