package com.medtrack.common.events;

public interface DomainEventPublisher {
    void publishInventoryChanged(InventoryChangedEvent event);

    void publishTransferStatusChanged(TransferStatusChangedEvent event);
}
