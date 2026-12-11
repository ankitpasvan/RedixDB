package com.redix.redixdb.storage;

import com.redix.redixdb.command.CommandRegistry;
import com.redix.redixdb.command.CommandResult;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EvictionTest {

    @Test
    void lruEvictsLeastRecentlyUsedKey() throws Exception {
        InMemoryDataStore store = new InMemoryDataStore();
        store.setEvictionPolicy(EvictionPolicy.ALLKEYS_LRU);
        store.set("a", "1111111111");
        Thread.sleep(5L);
        store.set("b", "2222222222");
        Thread.sleep(5L);
        store.get("a");
        long used = store.usedMemoryBytes();
        store.setMaxMemoryBytes(used);
        Thread.sleep(5L);
        store.set("c", "3333333333");
        assertTrue(store.exists("a"));
        assertFalse(store.exists("b"));
        assertTrue(store.exists("c"));
        assertEquals(1L, store.evictedKeys());
    }

    @Test
    void lfuEvictsLeastFrequentlyUsedKey() throws Exception {
        InMemoryDataStore store = new InMemoryDataStore();
        store.setEvictionPolicy(EvictionPolicy.ALLKEYS_LFU);
        store.set("popular", "1111111111");
        store.set("rare", "2222222222");
        for (int i = 0; i < 5; i++) {
            store.get("popular");
        }
        store.setMaxMemoryBytes(store.usedMemoryBytes());
        store.set("new", "3333333333");
        assertTrue(store.exists("popular"));
        assertFalse(store.exists("rare"));
        assertTrue(store.exists("new"));
    }

    @Test
    void noEvictionReturnsOomError() {
        InMemoryDataStore store = new InMemoryDataStore();
        CommandRegistry registry = CommandRegistry.createDefault(store);
        registry.dispatch(List.of("SET", "a", "1111111111"));
        registry.dispatch(List.of("CONFIG", "SET", "maxmemory-policy", "noeviction"));
        registry.dispatch(List.of("CONFIG", "SET", "maxmemory",
                Long.toString(store.usedMemoryBytes())));
        CommandResult result = registry.dispatch(List.of("SET", "b", "2222222222"));
        assertTrue(result.isError());
        assertTrue(result.value().startsWith("OOM"));
    }

    @Test
    void configGetAndSetWork() {
        InMemoryDataStore store = new InMemoryDataStore();
        CommandRegistry registry = CommandRegistry.createDefault(store);
        assertEquals("OK", registry.dispatch(
                List.of("CONFIG", "SET", "maxmemory", "1048576")).value());
        assertEquals(List.of("maxmemory", "1048576"),
                registry.dispatch(List.of("CONFIG", "GET", "maxmemory")).arrayValue());
        assertEquals("OK", registry.dispatch(
                List.of("CONFIG", "SET", "maxmemory-policy", "allkeys-lfu")).value());
        assertEquals(List.of("maxmemory-policy", "allkeys-lfu"),
                registry.dispatch(List.of("CONFIG", "GET", "maxmemory-policy")).arrayValue());
        assertTrue(registry.dispatch(
                List.of("CONFIG", "SET", "maxmemory-policy", "wrong")).isError());
    }

    @Test
    void infoReportsMemoryAndKeyspace() {
        InMemoryDataStore store = new InMemoryDataStore();
        CommandRegistry registry = CommandRegistry.createDefault(store);
        registry.dispatch(List.of("SET", "name", "ankit"));
        String info = registry.dispatch(List.of("INFO")).value();
        assertTrue(info.contains("# Memory"));
        assertTrue(info.contains("used_memory:"));
        assertTrue(info.contains("db0:keys=1"));
    }

    @Test
    void unlimitedMemoryEvictsNothing() {
        InMemoryDataStore store = new InMemoryDataStore();
        for (int i = 0; i < 100; i++) {
            store.set("key" + i, "value" + i);
        }
        assertEquals(100, store.size());
        assertEquals(0L, store.evictedKeys());
        assertTrue(store.usedMemoryBytes() > 0);
    }
}
