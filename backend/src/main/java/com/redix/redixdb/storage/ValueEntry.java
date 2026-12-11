package com.redix.redixdb.storage;

import java.util.Objects;

public class ValueEntry {

    private final DataType type;
    private final Object value;
    private volatile long expireAtMillis;
    private volatile long lastAccessMillis = System.currentTimeMillis();
    private final java.util.concurrent.atomic.AtomicLong accessCount =
            new java.util.concurrent.atomic.AtomicLong(1L);

    public ValueEntry(DataType type, Object value) {
        this(type, value, -1L);
    }

    public ValueEntry(DataType type, Object value, long expireAtMillis) {
        this.type = Objects.requireNonNull(type, "type must not be null");
        this.value = Objects.requireNonNull(value, "value must not be null");
        this.expireAtMillis = expireAtMillis;
    }

    public DataType getType() {
        return type;
    }

    public Object getValue() {
        return value;
    }

    public long getExpireAtMillis() {
        return expireAtMillis;
    }

    public void setExpireAtMillis(long expireAtMillis) {
        this.expireAtMillis = expireAtMillis;
    }

    public void clearExpiry() {
        this.expireAtMillis = -1L;
    }

    public boolean hasExpiry() {
        return expireAtMillis >= 0L;
    }

    public void touch() {
        lastAccessMillis = System.currentTimeMillis();
        accessCount.incrementAndGet();
    }

    public long getLastAccessMillis() {
        return lastAccessMillis;
    }

    public long getAccessCount() {
        return accessCount.get();
    }

    public boolean isExpired(long nowMillis) {
        return expireAtMillis >= 0L && nowMillis >= expireAtMillis;
    }
}
