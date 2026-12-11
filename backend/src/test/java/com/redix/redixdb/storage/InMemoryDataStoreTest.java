package com.redix.redixdb.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryDataStoreTest {

    private InMemoryDataStore store;

    @BeforeEach
    void setUp() {
        store = new InMemoryDataStore();
    }

    @Test
    void setAndGetReturnsValue() {
        store.set("name", "ankit");
        assertEquals("ankit", store.get("name").orElseThrow());
    }

    @Test
    void getMissingKeyReturnsEmpty() {
        assertTrue(store.get("missing").isEmpty());
    }

    @Test
    void setOverwritesExistingValue() {
        store.set("city", "delhi");
        store.set("city", "lucknow");
        assertEquals("lucknow", store.get("city").orElseThrow());
        assertEquals(1, store.size());
    }

    @Test
    void deleteRemovesExistingKeyOnlyOnce() {
        store.set("name", "ankit");
        assertTrue(store.delete("name"));
        assertFalse(store.delete("name"));
        assertTrue(store.get("name").isEmpty());
    }

    @Test
    void existsReflectsStoredKeys() {
        assertFalse(store.exists("name"));
        store.set("name", "ankit");
        assertTrue(store.exists("name"));
    }

    @Test
    void blankKeyAndNullValueAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> store.set(" ", "value"));
        assertThrows(IllegalArgumentException.class, () -> store.set("name", null));
        assertThrows(IllegalArgumentException.class, () -> store.get(null));
    }

    @Test
    void clearRemovesAllKeys() {
        store.set("a", "1");
        store.set("b", "2");
        store.clear();
        assertEquals(0, store.size());
    }

    @Test
    void concurrentSetsDoNotLoseKeys() throws Exception {
        int threads = 10;
        int keysPerThread = 100;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        for (int t = 0; t < threads; t++) {
            int threadId = t;
            executor.submit(() -> {
                for (int i = 0; i < keysPerThread; i++) {
                    store.set("key-" + threadId + "-" + i, "value-" + i);
                }
            });
        }
        executor.shutdown();
        assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        assertEquals(threads * keysPerThread, store.size());
    }
}
