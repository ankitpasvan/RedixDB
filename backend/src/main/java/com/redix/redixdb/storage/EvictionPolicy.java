package com.redix.redixdb.storage;

import java.util.Locale;

public enum EvictionPolicy {
    NOEVICTION,
    ALLKEYS_LRU,
    ALLKEYS_LFU;

    public String configName() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public static EvictionPolicy fromConfig(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "noeviction" -> NOEVICTION;
            case "allkeys-lru" -> ALLKEYS_LRU;
            case "allkeys-lfu" -> ALLKEYS_LFU;
            default -> throw new IllegalArgumentException(
                    "Invalid argument '" + value + "' for CONFIG SET 'maxmemory-policy'");
        };
    }
}
