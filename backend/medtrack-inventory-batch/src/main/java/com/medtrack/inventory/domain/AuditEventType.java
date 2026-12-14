package com.medtrack.inventory.domain;

public enum AuditEventType {
    RECEIVED,
    DISPENSED,
    RESERVED,
    RELEASED,
    TRANSFERRED_OUT,
    TRANSFERRED_IN,
    EXPIRED_FLAGGED,
    QUARANTINED,
    ADJUSTED
}
