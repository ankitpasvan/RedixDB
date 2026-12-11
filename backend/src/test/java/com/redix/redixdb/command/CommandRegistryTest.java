package com.redix.redixdb.command;

import com.redix.redixdb.storage.InMemoryDataStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandRegistryTest {

    private CommandRegistry registry;

    @BeforeEach
    void setUp() {
        registry = CommandRegistry.createDefault(new InMemoryDataStore());
    }

    @Test
    void pingReturnsPongAndEchoesMessage() {
        CommandResult pong = registry.dispatch(List.of("PING"));
        assertEquals(CommandResult.Kind.SIMPLE_STRING, pong.kind());
        assertEquals("PONG", pong.value());

        CommandResult echo = registry.dispatch(List.of("ping", "hello"));
        assertEquals(CommandResult.Kind.BULK_STRING, echo.kind());
        assertEquals("hello", echo.value());
    }

    @Test
    void setAndGetRoundTrip() {
        assertEquals("OK", registry.dispatch(List.of("SET", "name", "ankit")).value());
        CommandResult result = registry.dispatch(List.of("GET", "name"));
        assertEquals(CommandResult.Kind.BULK_STRING, result.kind());
        assertEquals("ankit", result.value());
    }

    @Test
    void getMissingKeyReturnsNil() {
        CommandResult result = registry.dispatch(List.of("GET", "missing"));
        assertEquals(CommandResult.Kind.NIL, result.kind());
    }

    @Test
    void delCountsOnlyDeletedKeys() {
        registry.dispatch(List.of("SET", "a", "1"));
        registry.dispatch(List.of("SET", "b", "2"));
        CommandResult result = registry.dispatch(List.of("DEL", "a", "b", "missing"));
        assertEquals(2L, result.intValue());
    }

    @Test
    void existsCountsExistingKeys() {
        registry.dispatch(List.of("SET", "a", "1"));
        CommandResult result = registry.dispatch(List.of("EXISTS", "a", "missing", "a"));
        assertEquals(2L, result.intValue());
    }

    @Test
    void unknownCommandReturnsError() {
        CommandResult result = registry.dispatch(List.of("NOPE"));
        assertTrue(result.isError());
        assertTrue(result.value().contains("unknown command"));
    }

    @Test
    void wrongArgumentCountReturnsError() {
        assertTrue(registry.dispatch(List.of("SET", "onlykey")).isError());
        assertTrue(registry.dispatch(List.of("GET")).isError());
        assertTrue(registry.dispatch(List.of("DEL")).isError());
    }

    @Test
    void commandNamesAreCaseInsensitive() {
        registry.dispatch(List.of("set", "name", "ankit"));
        assertEquals("ankit", registry.dispatch(List.of("gEt", "name")).value());
    }
}
