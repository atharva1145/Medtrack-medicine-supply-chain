package com.medtrack.notification.service;

import com.medtrack.common.events.InventoryChangedEvent;
import com.medtrack.common.events.RabbitMqConfig;
import com.medtrack.common.events.TransferStatusChangedEvent;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("prod")
public class RabbitNotificationConsumer {

    private final NotificationService notificationService;

    public RabbitNotificationConsumer(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = RabbitMqConfig.INVENTORY_QUEUE)
    public void consumeInventoryEvent(InventoryChangedEvent event) {
        notificationService.evaluateBatchEvent(event);
    }

    @RabbitListener(queues = RabbitMqConfig.TRANSFER_QUEUE)
    public void consumeTransferEvent(TransferStatusChangedEvent event) {
        notificationService.handleTransferEvent(event);
    }
}
