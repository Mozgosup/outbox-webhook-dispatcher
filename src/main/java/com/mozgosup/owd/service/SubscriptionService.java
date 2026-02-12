package com.mozgosup.owd.service;

import com.mozgosup.owd.api.dto.CreateSubscriptionRequest;
import com.mozgosup.owd.api.dto.CreateSubscriptionResponse;
import com.mozgosup.owd.persistence.entity.Subscription;
import com.mozgosup.owd.persistence.repository.SubscriptionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;

    public SubscriptionService(SubscriptionRepository subscriptionRepository) {
        this.subscriptionRepository = subscriptionRepository;
    }

    @Transactional
    public CreateResult createSubscription(CreateSubscriptionRequest request) {
        var existing = subscriptionRepository.findByEventTypeAndCallbackUrl(
                request.eventType(),
                request.callbackUrl()
        );
        if (existing.isPresent()) {
            return new CreateResult(toResponse(existing.get()), false);
        }

        var subscription = new Subscription();
        subscription.setEventType(request.eventType());
        subscription.setCallbackUrl(request.callbackUrl());
        subscription.setSecret(request.secret());

        try {
            var saved = subscriptionRepository.save(subscription);
            return new CreateResult(toResponse(saved), true);
        } catch (DataIntegrityViolationException ex) { //race condition protection  
            var duplicate = subscriptionRepository.findByEventTypeAndCallbackUrl(
                    request.eventType(),
                    request.callbackUrl()
            );
            if (duplicate.isPresent()) {
                return new CreateResult(toResponse(duplicate.get()), false);
            }
            throw ex;
        }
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
