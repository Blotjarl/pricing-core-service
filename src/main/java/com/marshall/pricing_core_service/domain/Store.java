package com.marshall.pricing_core_service.domain;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "stores")
public class Store {

    @Id
    @Generated(event = EventType.INSERT)
    @Column(name = "id", updatable = false, nullable = false, insertable = false)
    private UUID id;

    @Column(name = "store_number", nullable = false, unique = true)
    private String storeNumber;

    @Column(name = "name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false)
    private EntityStatus status;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, updatable = false, insertable = false)
    private Instant createdAt;

    protected Store() {
    }

    public Store(String storeNumber, String name, EntityStatus status) {
        this.storeNumber = storeNumber;
        this.name = name;
        this.status = status;
    }

    public UUID getId() {
        return id;
    }

    public String getStoreNumber() {
        return storeNumber;
    }

    public String getName() {
        return name;
    }

    public EntityStatus getStatus() {
        return status;
    }

    public void setStatus(EntityStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
