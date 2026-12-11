package com.redix.redixdb.persistence;

import com.redix.redixdb.command.CommandRegistry;
import com.redix.redixdb.command.SaveCommand;
import com.redix.redixdb.storage.InMemoryDataStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersistenceTest {

    @TempDir
    Path tempDir;

    @Test
    void aofReplayRestoresDataAfterRestart() throws Exception {
        Path aof = tempDir.resolve("appendonly.aof");
        InMemoryDataStore store = new InMemoryDataStore();
        CommandRegistry registry = CommandRegistry.createDefault(store);
        try (AofWriter writer = new AofWriter(aof)) {
            registry.setWriteListener(writer::append);
            registry.dispatch(List.of("SET", "name", "ankit"));
            registry.dispatch(List.of("RPUSH", "tasks", "a", "b"));
            registry.dispatch(List.of("HSET", "user:1", "city", "lucknow"));
            registry.dispatch(List.of("ZADD", "board", "10", "ankit"));
            registry.dispatch(List.of("GET", "name"));
        }
        InMemoryDataStore restored = new InMemoryDataStore();
        CommandRegistry restoredRegistry = CommandRegistry.createDefault(restored);
        int applied = new AofLoader().load(aof, restoredRegistry);
        assertEquals(4, applied);
        assertEquals("ankit", restoredRegistry.dispatch(List.of("GET", "name")).value());
        assertEquals(List.of("a", "b"),
                restoredRegistry.dispatch(List.of("LRANGE", "tasks", "0", "-1")).arrayValue());
        assertEquals("lucknow", restoredRegistry.dispatch(List.of("HGET", "user:1", "city")).value());
        assertEquals("10", restoredRegistry.dispatch(List.of("ZSCORE", "board", "ankit")).value());
    }

    @Test
    void aofKeepsAbsoluteExpiry() throws Exception {
        Path aof = tempDir.resolve("appendonly.aof");
        InMemoryDataStore store = new InMemoryDataStore();
        CommandRegistry registry = CommandRegistry.createDefault(store);
        try (AofWriter writer = new AofWriter(aof)) {
            registry.setWriteListener(writer::append);
            registry.dispatch(List.of("SET", "otp", "123456", "EX", "60"));
        }
        String content = Files.readString(aof, StandardCharsets.UTF_8);
        assertTrue(content.contains("PXAT"));

        InMemoryDataStore restored = new InMemoryDataStore();
        CommandRegistry restoredRegistry = CommandRegistry.createDefault(restored);
        new AofLoader().load(aof, restoredRegistry);
        long ttl = restoredRegistry.dispatch(List.of("TTL", "otp")).intValue();
        assertTrue(ttl > 0 && ttl <= 60);
    }

    @Test
    void corruptAofTailIsTolerated() throws Exception {
        Path aof = tempDir.resolve("appendonly.aof");
        Files.writeString(aof,
                "*3\r\n$3\r\nSET\r\n$4\r\nname\r\n$5\r\nankit\r\n*2\r\n$3\r\nGET\r\n$4\r\nna",
                StandardCharsets.UTF_8);
        InMemoryDataStore restored = new InMemoryDataStore();
        CommandRegistry registry = CommandRegistry.createDefault(restored);
        int applied = new AofLoader().load(aof, registry);
        assertEquals(1, applied);
        assertEquals("ankit", registry.dispatch(List.of("GET", "name")).value());
    }

    @Test
    void rdbSaveAndLoadRestoresAllTypes() throws Exception {
        Path rdb = tempDir.resolve("dump.rdb");
        InMemoryDataStore store = new InMemoryDataStore();
        CommandRegistry registry = CommandRegistry.createDefault(store);
        registry.dispatch(List.of("SET", "name", "ankit", "EX", "600"));
        registry.dispatch(List.of("RPUSH", "tasks", "a", "b"));
        registry.dispatch(List.of("SADD", "tags", "java", "redis"));
        registry.dispatch(List.of("HSET", "user:1", "city", "lucknow"));
        registry.dispatch(List.of("ZADD", "board", "10", "ankit", "20", "priya"));

        new RdbSnapshot().save(store, rdb);
        assertTrue(Files.exists(rdb));

        InMemoryDataStore restored = new InMemoryDataStore();
        int loaded = new RdbSnapshot().load(restored, rdb);
        assertEquals(5, loaded);
        CommandRegistry restoredRegistry = CommandRegistry.createDefault(restored);
        assertEquals("ankit", restoredRegistry.dispatch(List.of("GET", "name")).value());
        assertEquals(List.of("a", "b"),
                restoredRegistry.dispatch(List.of("LRANGE", "tasks", "0", "-1")).arrayValue());
        assertEquals(2L, restoredRegistry.dispatch(List.of("SCARD", "tags")).intValue());
        assertEquals("lucknow", restoredRegistry.dispatch(List.of("HGET", "user:1", "city")).value());
        assertEquals(List.of("ankit", "priya"),
                restoredRegistry.dispatch(List.of("ZRANGE", "board", "0", "-1")).arrayValue());
        long ttl = restoredRegistry.dispatch(List.of("TTL", "name")).intValue();
        assertTrue(ttl > 0 && ttl <= 600);
    }

    @Test
    void saveCommandWritesRdbFile() throws Exception {
        Path rdb = tempDir.resolve("dump.rdb");
        InMemoryDataStore store = new InMemoryDataStore();
        store.set("name", "ankit");
        CommandRegistry registry = CommandRegistry.createDefault(store);
        registry.register(new SaveCommand(store, rdb));
        assertEquals("OK", registry.dispatch(List.of("SAVE")).value());
        assertTrue(Files.size(rdb) > 0);
    }

    @Test
    void aofRewriteCompactsHistory() throws Exception {
        Path aof = tempDir.resolve("appendonly.aof");
        InMemoryDataStore store = new InMemoryDataStore();
        CommandRegistry registry = CommandRegistry.createDefault(store);
        try (AofWriter writer = new AofWriter(aof)) {
            registry.setWriteListener(writer::append);
            registry.dispatch(List.of("SET", "counter", "1"));
            registry.dispatch(List.of("SET", "counter", "2"));
            registry.dispatch(List.of("SET", "counter", "3"));
            writer.rewrite(store);
            registry.dispatch(List.of("SET", "name", "ankit"));
        }
        InMemoryDataStore restored = new InMemoryDataStore();
        CommandRegistry restoredRegistry = CommandRegistry.createDefault(restored);
        new AofLoader().load(aof, restoredRegistry);
        assertEquals("3", restoredRegistry.dispatch(List.of("GET", "counter")).value());
        assertEquals("ankit", restoredRegistry.dispatch(List.of("GET", "name")).value());
    }
}
