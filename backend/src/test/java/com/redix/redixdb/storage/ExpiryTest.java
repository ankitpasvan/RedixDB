package com.redix.redixdb.storage;

import com.redix.redixdb.command.CommandRegistry;
import com.redix.redixdb.command.CommandResult;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExpiryTest {

    @Test
    void keyDisappearsAfterTtl() throws Exception {
        InMemoryDataStore store = new InMemoryDataStore();
        store.set("session", "abc", 50L);
        assertTrue(store.get("session").isPresent());
        Thread.sleep(120L);
        assertTrue(store.get("session").isEmpty());
        assertFalse(store.exists("session"));
    }

    @Test
    void ttlReturnsMinusTwoForMissingAndMinusOneForNoExpiry() {
        InMemoryDataStore store = new InMemoryDataStore();
        assertEquals(-2L, store.ttl("missing"));
        store.set("name", "ankit");
        assertEquals(-1L, store.ttl("name"));
        assertEquals(-1L, store.pttl("name"));
    }

    @Test
    void expireAndPersistWork() {
        InMemoryDataStore store = new InMemoryDataStore();
        store.set("name", "ankit");
        assertTrue(store.expire("name", 60_000L));
        long ttl = store.ttl("name");
        assertTrue(ttl > 0 && ttl <= 60);
        assertTrue(store.persist("name"));
        assertEquals(-1L, store.ttl("name"));
        assertFalse(store.expire("missing", 1000L));
        assertFalse(store.persist("name"));
    }

    @Test
    void purgeExpiredRemovesOnlyExpiredKeys() throws Exception {
        InMemoryDataStore store = new InMemoryDataStore();
        store.set("short", "x", 40L);
        store.set("long", "y", 60_000L);
        store.set("forever", "z");
        Thread.sleep(100L);
        assertEquals(1, store.purgeExpired());
        assertEquals(2, store.size());
    }

    @Test
    void expiryManagerRemovesKeysInBackground() throws Exception {
        InMemoryDataStore store = new InMemoryDataStore();
        store.set("otp", "123456", 50L);
        try (ExpiryManager manager = new ExpiryManager(store, 20L)) {
            manager.start();
            Thread.sleep(200L);
            assertEquals(0, store.size());
        }
    }

    @Test
    void setWithExAndPxOptions() {
        CommandRegistry registry = CommandRegistry.createDefault(new InMemoryDataStore());
        assertEquals("OK", registry.dispatch(List.of("SET", "a", "1", "EX", "60")).value());
        long ttl = registry.dispatch(List.of("TTL", "a")).intValue();
        assertTrue(ttl > 0 && ttl <= 60);

        assertEquals("OK", registry.dispatch(List.of("SET", "b", "2", "PX", "60000")).value());
        long pttl = registry.dispatch(List.of("PTTL", "b")).intValue();
        assertTrue(pttl > 0 && pttl <= 60_000L);
    }

    @Test
    void expireTtlPersistCommands() {
        CommandRegistry registry = CommandRegistry.createDefault(new InMemoryDataStore());
        registry.dispatch(List.of("SET", "name", "ankit"));
        assertEquals(1L, registry.dispatch(List.of("EXPIRE", "name", "60")).intValue());
        assertEquals(0L, registry.dispatch(List.of("EXPIRE", "missing", "60")).intValue());
        assertEquals(1L, registry.dispatch(List.of("PERSIST", "name")).intValue());
        assertEquals(-1L, registry.dispatch(List.of("TTL", "name")).intValue());
        assertEquals(-2L, registry.dispatch(List.of("TTL", "missing")).intValue());
    }

    @Test
    void invalidExpiryIsRejected() {
        CommandRegistry registry = CommandRegistry.createDefault(new InMemoryDataStore());
        CommandResult result = registry.dispatch(List.of("SET", "a", "1", "EX", "0"));
        assertTrue(result.isError());
        assertTrue(registry.dispatch(List.of("SET", "a", "1", "XX", "10")).isError());
        assertTrue(registry.dispatch(List.of("EXPIRE", "a", "abc")).isError());
    }
}
