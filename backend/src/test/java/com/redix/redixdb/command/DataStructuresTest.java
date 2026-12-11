package com.redix.redixdb.command;

import com.redix.redixdb.storage.InMemoryDataStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataStructuresTest {

    private CommandRegistry registry;

    @BeforeEach
    void setUp() {
        registry = CommandRegistry.createDefault(new InMemoryDataStore());
    }

    @Test
    void listPushPopAndRange() {
        assertEquals(3L, registry.dispatch(List.of("RPUSH", "tasks", "a", "b", "c")).intValue());
        assertEquals(4L, registry.dispatch(List.of("LPUSH", "tasks", "start")).intValue());
        assertEquals(List.of("start", "a", "b", "c"),
                registry.dispatch(List.of("LRANGE", "tasks", "0", "-1")).arrayValue());
        assertEquals(List.of("b", "c"),
                registry.dispatch(List.of("LRANGE", "tasks", "-2", "-1")).arrayValue());
        assertEquals("start", registry.dispatch(List.of("LPOP", "tasks")).value());
        assertEquals("c", registry.dispatch(List.of("RPOP", "tasks")).value());
        assertEquals(2L, registry.dispatch(List.of("LLEN", "tasks")).intValue());
    }

    @Test
    void listPopWithCountReturnsArrayAndDeletesEmptyKey() {
        registry.dispatch(List.of("RPUSH", "q", "a", "b"));
        assertEquals(List.of("a", "b"),
                registry.dispatch(List.of("LPOP", "q", "5")).arrayValue());
        assertEquals(0L, registry.dispatch(List.of("EXISTS", "q")).intValue());
        assertEquals(CommandResult.Kind.NIL, registry.dispatch(List.of("LPOP", "q")).kind());
    }

    @Test
    void setCommandsDeduplicateMembers() {
        assertEquals(2L, registry.dispatch(List.of("SADD", "tags", "java", "redis", "java")).intValue());
        assertEquals(1L, registry.dispatch(List.of("SISMEMBER", "tags", "java")).intValue());
        assertEquals(0L, registry.dispatch(List.of("SISMEMBER", "tags", "python")).intValue());
        assertEquals(Set.of("java", "redis"),
                Set.copyOf(registry.dispatch(List.of("SMEMBERS", "tags")).arrayValue()));
        assertEquals(2L, registry.dispatch(List.of("SCARD", "tags")).intValue());
        assertEquals(1L, registry.dispatch(List.of("SREM", "tags", "java", "missing")).intValue());
    }

    @Test
    void hashCommands() {
        assertEquals(2L, registry.dispatch(
                List.of("HSET", "user:1", "name", "ankit", "city", "lucknow")).intValue());
        assertEquals(0L, registry.dispatch(List.of("HSET", "user:1", "name", "ankit2")).intValue());
        assertEquals("ankit2", registry.dispatch(List.of("HGET", "user:1", "name")).value());
        assertEquals(CommandResult.Kind.NIL,
                registry.dispatch(List.of("HGET", "user:1", "missing")).kind());
        List<String> all = registry.dispatch(List.of("HGETALL", "user:1")).arrayValue();
        assertEquals(4, all.size());
        assertTrue(all.containsAll(List.of("name", "ankit2", "city", "lucknow")));
        assertEquals(2L, registry.dispatch(List.of("HLEN", "user:1")).intValue());
        assertEquals(1L, registry.dispatch(List.of("HDEL", "user:1", "city")).intValue());
    }

    @Test
    void sortedSetOrdersByScoreThenMember() {
        assertEquals(3L, registry.dispatch(List.of(
                "ZADD", "leaderboard", "10", "ankit", "30", "rahul", "20", "priya")).intValue());
        assertEquals(List.of("ankit", "priya", "rahul"),
                registry.dispatch(List.of("ZRANGE", "leaderboard", "0", "-1")).arrayValue());
        assertEquals(List.of("ankit", "10", "priya", "20"),
                registry.dispatch(List.of("ZRANGE", "leaderboard", "0", "1", "WITHSCORES")).arrayValue());
        assertEquals("30", registry.dispatch(List.of("ZSCORE", "leaderboard", "rahul")).value());
        assertEquals(3L, registry.dispatch(List.of("ZCARD", "leaderboard")).intValue());
        assertEquals(0L, registry.dispatch(List.of("ZADD", "leaderboard", "40", "ankit")).intValue());
        assertEquals(List.of("priya", "rahul", "ankit"),
                registry.dispatch(List.of("ZRANGE", "leaderboard", "0", "-1")).arrayValue());
        assertEquals(1L, registry.dispatch(List.of("ZREM", "leaderboard", "priya")).intValue());
    }

    @Test
    void wrongTypeReturnsError() {
        registry.dispatch(List.of("SET", "name", "ankit"));
        CommandResult result = registry.dispatch(List.of("LPUSH", "name", "x"));
        assertTrue(result.isError());
        assertTrue(result.value().startsWith("WRONGTYPE"));

        registry.dispatch(List.of("RPUSH", "tasks", "a"));
        assertTrue(registry.dispatch(List.of("GET", "tasks")).isError());
        assertTrue(registry.dispatch(List.of("HSET", "tasks", "f", "v")).isError());
    }

    @Test
    void invalidArgumentsReturnErrors() {
        assertTrue(registry.dispatch(List.of("HSET", "h", "field")).isError());
        assertTrue(registry.dispatch(List.of("ZADD", "z", "abc", "member")).isError());
        assertTrue(registry.dispatch(List.of("LRANGE", "l", "x", "1")).isError());
        assertTrue(registry.dispatch(List.of("ZRANGE", "z", "0", "-1", "WRONG")).isError());
    }

    @Test
    void missingKeysReturnEmptyResults() {
        assertEquals(List.of(), registry.dispatch(List.of("LRANGE", "missing", "0", "-1")).arrayValue());
        assertEquals(List.of(), registry.dispatch(List.of("SMEMBERS", "missing")).arrayValue());
        assertEquals(List.of(), registry.dispatch(List.of("HGETALL", "missing")).arrayValue());
        assertEquals(List.of(), registry.dispatch(List.of("ZRANGE", "missing", "0", "-1")).arrayValue());
        assertEquals(0L, registry.dispatch(List.of("LLEN", "missing")).intValue());
    }
}
