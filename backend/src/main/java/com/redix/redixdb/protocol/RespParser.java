package com.redix.redixdb.protocol;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class RespParser {

    static final int MAX_ARRAY_LENGTH = 1024;
    static final int MAX_BULK_LENGTH = 10 * 1024 * 1024;

    public List<String> parseCommand(InputStream input) throws IOException {
        int first = input.read();
        if (first == -1) {
            return null;
        }
        if (first == '*') {
            return parseArray(input);
        }
        String line = (char) first + readLine(input);
        if (line.isBlank()) {
            return List.of();
        }
        return List.of(line.trim().split("\\s+"));
    }

    private List<String> parseArray(InputStream input) throws IOException {
        int length = parseLength(readLine(input), "array");
        if (length == -1) {
            return List.of();
        }
        if (length < 0 || length > MAX_ARRAY_LENGTH) {
            throw new RespException("Protocol error: invalid array length");
        }
        List<String> parts = new ArrayList<>(length);
        for (int i = 0; i < length; i++) {
            int type = input.read();
            if (type == -1) {
                throw new RespException("Protocol error: unexpected end of stream");
            }
            if (type != '$') {
                throw new RespException("Protocol error: expected '$', got '" + (char) type + "'");
            }
            parts.add(parseBulkString(input));
        }
        return parts;
    }

    private String parseBulkString(InputStream input) throws IOException {
        int length = parseLength(readLine(input), "bulk string");
        if (length == -1) {
            return null;
        }
        if (length < 0 || length > MAX_BULK_LENGTH) {
            throw new RespException("Protocol error: invalid bulk string length");
        }
        byte[] data = input.readNBytes(length);
        if (data.length < length) {
            throw new RespException("Protocol error: unexpected end of stream");
        }
        int cr = input.read();
        int lf = input.read();
        if (cr != '\r' || lf != '\n') {
            throw new RespException("Protocol error: expected CRLF after bulk string");
        }
        return new String(data, StandardCharsets.UTF_8);
    }

    private int parseLength(String line, String what) throws RespException {
        try {
            return Integer.parseInt(line.trim());
        } catch (NumberFormatException e) {
            throw new RespException("Protocol error: invalid " + what + " length");
        }
    }

    private String readLine(InputStream input) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int previous = -1;
        int current;
        while ((current = input.read()) != -1) {
            if (previous == '\r' && current == '\n') {
                byte[] bytes = buffer.toByteArray();
                return new String(bytes, 0, bytes.length - 1, StandardCharsets.UTF_8);
            }
            buffer.write(current);
            previous = current;
        }
        throw new RespException("Protocol error: unexpected end of stream");
    }
}
