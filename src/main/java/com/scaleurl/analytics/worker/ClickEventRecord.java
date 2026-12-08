package com.scaleurl.analytics.worker;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "click_events")
public class ClickEventRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true)
    private UUID eventId;

    @Column(name = "short_code", nullable = false, length = 6)
    private String shortCode;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "user_agent", length = 512)
    private String userAgent;

    @Column(name = "referrer", length = 2048)
    private String referrer;

    @Column(name = "client_address", length = 64)
    private String clientAddress;

    protected ClickEventRecord() {
    }

    public ClickEventRecord(
            UUID eventId,
            String shortCode,
            Instant occurredAt,
            String userAgent,
            String referrer,
            String clientAddress
    ) {
        this.eventId = eventId;
        this.shortCode = shortCode;
        this.occurredAt = occurredAt;
        this.userAgent = userAgent;
        this.referrer = referrer;
        this.clientAddress = clientAddress;
    }

    public Long getId() {
        return id;
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getShortCode() {
        return shortCode;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public String getReferrer() {
        return referrer;
    }

    public String getClientAddress() {
        return clientAddress;
    }
}
