package com.medtrack.common.events;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!prod")
public class InMemoryDomainEventPublisher implements DomainEventPublisher {

    private final ApplicationEventPublisher eventPublisher;

    public InMemoryDomainEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Override
    public void publishInventoryChanged(InventoryChangedEvent event) {
        eventPublisher.publishEvent(event);
    }

    @Override
    public void publishTransferStatusChanged(TransferStatusChangedEvent event) {
        eventPublisher.publishEvent(event);
    }
}
