package com.redix.redixdb.storage;

public record SnapshotEntry(DataType type, Object value, long expireAtMillis) {
}
