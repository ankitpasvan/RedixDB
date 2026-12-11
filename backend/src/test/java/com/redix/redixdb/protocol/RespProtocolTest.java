package com.redix.redixdb.protocol;

import com.redix.redixdb.command.CommandRegistry;
import com.redix.redixdb.command.CommandResult;
import com.redix.redixdb.storage.InMemoryDataStore;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RespProtocolTest {

    private final RespParser parser = new RespParser();
    private final RespEncoder encoder = new RespEncoder();

    private ByteArrayInputStream input(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    private String text(byte[] bytes) {
        return new String(bytes, StandardCharsets.UTF_8);
    }

    @Test
    void parsesArrayCommand() throws Exception {
        List<String> parts = parser.parseCommand(
                input("*3\r\n$3\r\nSET\r\n$4\r\nname\r\n$5\r\nankit\r\n"));
        assertEquals(List.of("SET", "name", "ankit"), parts);
    }

    @Test
    void parsesInlineCommand() throws Exception {
        assertEquals(List.of("PING"), parser.parseCommand(input("PING\r\n")));
    }

    @Test
    void parsesBulkStringWithSpaces() throws Exception {
        List<String> parts = parser.parseCommand(
                input("*3\r\n$3\r\nSET\r\n$3\r\nmsg\r\n$11\r\nhello world\r\n"));
        assertEquals("hello world", parts.get(2));
    }

    @Test
    void endOfStreamReturnsNull() throws Exception {
        assertNull(parser.parseCommand(input("")));
    }

    @Test
    void invalidProtocolThrows() {
        assertThrows(RespException.class,
                () -> parser.parseCommand(input("*2\r\n+SET\r\n$4\r\nname\r\n")));
        assertThrows(RespException.class,
                () -> parser.parseCommand(input("*1\r\n$5\r\nabc\r\n")));
    }

    @Test
    void encodesEveryResultKind() {
        assertEquals("+OK\r\n", text(encoder.encode(CommandResult.ok())));
        assertEquals("-ERR unknown command 'NOPE'\r\n",
                text(encoder.encode(CommandResult.error("ERR unknown command 'NOPE'"))));
        assertEquals(":2\r\n", text(encoder.encode(CommandResult.integer(2))));
        assertEquals("$5\r\nankit\r\n", text(encoder.encode(CommandResult.bulk("ankit"))));
        assertEquals("$-1\r\n", text(encoder.encode(CommandResult.nil())));
    }

    @Test
    void encodesArray() {
        assertEquals("*2\r\n$7\r\nmessage\r\n$5\r\nhello\r\n",
                text(encoder.encodeArray(List.of("message", "hello"))));
    }

    @Test
    void parserRegistryAndEncoderWorkTogether() throws Exception {
        CommandRegistry registry = CommandRegistry.createDefault(new InMemoryDataStore());
        List<String> set = parser.parseCommand(
                input("*3\r\n$3\r\nSET\r\n$4\r\nname\r\n$5\r\nankit\r\n"));
        assertEquals("+OK\r\n", text(encoder.encode(registry.dispatch(set))));

        List<String> get = parser.parseCommand(input("*2\r\n$3\r\nGET\r\n$4\r\nname\r\n"));
        assertEquals("$5\r\nankit\r\n", text(encoder.encode(registry.dispatch(get))));
    }
}
