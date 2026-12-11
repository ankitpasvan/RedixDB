package com.redix.redixdb.protocol;

import com.redix.redixdb.command.CommandResult;

import java.nio.charset.StandardCharsets;
import java.util.List;

public class RespEncoder {

    public byte[] encode(CommandResult result) {
        return switch (result.kind()) {
            case SIMPLE_STRING -> bytes("+" + result.value() + "\r\n");
            case ERROR -> bytes("-" + result.value() + "\r\n");
            case INTEGER -> bytes(":" + result.intValue() + "\r\n");
            case BULK_STRING -> encodeBulk(result.value());
            case NIL -> bytes("$-1\r\n");
            case ARRAY -> encodeArray(result.arrayValue());
            case ARRAY_OF_RESULTS -> encodeResults(result.resultsValue());
        };
    }

    public byte[] encodeBulk(String value) {
        if (value == null) {
            return bytes("$-1\r\n");
        }
        byte[] data = value.getBytes(StandardCharsets.UTF_8);
        byte[] header = bytes("$" + data.length + "\r\n");
        byte[] footer = bytes("\r\n");
        byte[] out = new byte[header.length + data.length + footer.length];
        System.arraycopy(header, 0, out, 0, header.length);
        System.arraycopy(data, 0, out, header.length, data.length);
        System.arraycopy(footer, 0, out, header.length + data.length, footer.length);
        return out;
    }

    public byte[] encodeArray(List<String> values) {
        StringBuilder header = new StringBuilder("*" + values.size() + "\r\n");
        int total = header.length();
        byte[][] parts = new byte[values.size()][];
        for (int i = 0; i < values.size(); i++) {
            parts[i] = encodeBulk(values.get(i));
            total += parts[i].length;
        }
        byte[] out = new byte[total];
        byte[] headerBytes = bytes(header.toString());
        System.arraycopy(headerBytes, 0, out, 0, headerBytes.length);
        int offset = headerBytes.length;
        for (byte[] part : parts) {
            System.arraycopy(part, 0, out, offset, part.length);
            offset += part.length;
        }
        return out;
    }

    public byte[] encodeResults(List<CommandResult> results) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try {
            out.write(bytes("*" + results.size() + "\r\n"));
            for (CommandResult result : results) {
                out.write(encode(result));
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        return out.toByteArray();
    }

    private byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
