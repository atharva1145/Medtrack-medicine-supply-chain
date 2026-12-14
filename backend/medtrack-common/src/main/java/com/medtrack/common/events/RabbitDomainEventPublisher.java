package com.medtrack.common.events;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("prod")
public class RabbitDomainEventPublisher implements DomainEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ApplicationEventPublisher localPublisher;

    public RabbitDomainEventPublisher(RabbitTemplate rabbitTemplate, ApplicationEventPublisher localPublisher) {
        this.rabbitTemplate = rabbitTemplate;
        this.localPublisher = localPublisher;
    }

    @Override
    public void publishInventoryChanged(InventoryChangedEvent event) {
        rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE_NAME, RabbitMqConfig.INVENTORY_ROUTING_KEY, event);
        localPublisher.publishEvent(event);
    }

    @Override
    public void publishTransferStatusChanged(TransferStatusChangedEvent event) {
        rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE_NAME, RabbitMqConfig.TRANSFER_ROUTING_KEY, event);
        localPublisher.publishEvent(event);
    }
}
