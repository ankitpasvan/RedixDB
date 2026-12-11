package com.redix.redixdb.persistence;

import com.redix.redixdb.storage.DataStore;
import com.redix.redixdb.storage.DataType;
import com.redix.redixdb.storage.SnapshotEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RdbSnapshot {

    private static final Logger log = LoggerFactory.getLogger(RdbSnapshot.class);
    private static final String MAGIC = "REDIXDB";
    private static final int VERSION = 1;

    public void save(DataStore store, Path path) throws IOException {
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        Map<String, SnapshotEntry> snapshot = store.snapshot();
        try (DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(Files.newOutputStream(temp)))) {
            writeString(out, MAGIC);
            out.writeInt(VERSION);
            out.writeInt(snapshot.size());
            for (Map.Entry<String, SnapshotEntry> item : snapshot.entrySet()) {
                writeString(out, item.getKey());
                SnapshotEntry entry = item.getValue();
                out.writeByte(entry.type().ordinal());
                out.writeLong(entry.expireAtMillis());
                writeValue(out, entry);
            }
        }
        Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        log.info("RDB snapshot saved {} key(s) to {}", snapshot.size(), path);
    }

    @SuppressWarnings("unchecked")
    private void writeValue(DataOutputStream out, SnapshotEntry entry) throws IOException {
        switch (entry.type()) {
            case STRING -> writeString(out, (String) entry.value());
            case LIST -> {
                List<String> list = (List<String>) entry.value();
                out.writeInt(list.size());
                for (String value : list) {
                    writeString(out, value);
                }
            }
            case SET -> {
                Set<String> set = (Set<String>) entry.value();
                out.writeInt(set.size());
                for (String value : set) {
                    writeString(out, value);
                }
            }
            case HASH -> {
                Map<String, String> hash = (Map<String, String>) entry.value();
                out.writeInt(hash.size());
                for (Map.Entry<String, String> field : hash.entrySet()) {
                    writeString(out, field.getKey());
                    writeString(out, field.getValue());
                }
            }
            case SORTED_SET -> {
                Map<String, Double> sorted = (Map<String, Double>) entry.value();
                out.writeInt(sorted.size());
                for (Map.Entry<String, Double> member : sorted.entrySet()) {
                    writeString(out, member.getKey());
                    out.writeDouble(member.getValue());
                }
            }
        }
    }

    public int load(DataStore store, Path path) throws IOException {
        if (!Files.exists(path) || Files.size(path) == 0) {
            return 0;
        }
        Map<String, SnapshotEntry> snapshot = new LinkedHashMap<>();
        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(path)))) {
            String magic = readString(in);
            if (!MAGIC.equals(magic)) {
                throw new IOException("Invalid RDB file: bad magic");
            }
            int version = in.readInt();
            if (version != VERSION) {
                throw new IOException("Unsupported RDB version: " + version);
            }
            int count = in.readInt();
            for (int i = 0; i < count; i++) {
                String key = readString(in);
                DataType type = DataType.values()[in.readByte()];
                long expireAt = in.readLong();
                Object value = readValue(in, type);
                snapshot.put(key, new SnapshotEntry(type, value, expireAt));
            }
        }
        store.restore(snapshot);
        log.info("RDB snapshot loaded {} key(s) from {}", snapshot.size(), path);
        return snapshot.size();
    }

    private Object readValue(DataInputStream in, DataType type) throws IOException {
        return switch (type) {
            case STRING -> readString(in);
            case LIST -> {
                int size = in.readInt();
                List<String> list = new ArrayList<>(size);
                for (int i = 0; i < size; i++) {
                    list.add(readString(in));
                }
                yield list;
            }
            case SET -> {
                int size = in.readInt();
                Set<String> set = new HashSet<>();
                for (int i = 0; i < size; i++) {
                    set.add(readString(in));
                }
                yield set;
            }
            case HASH -> {
                int size = in.readInt();
                Map<String, String> hash = new HashMap<>();
                for (int i = 0; i < size; i++) {
                    hash.put(readString(in), readString(in));
                }
                yield hash;
            }
            case SORTED_SET -> {
                int size = in.readInt();
                Map<String, Double> sorted = new HashMap<>();
                for (int i = 0; i < size; i++) {
                    sorted.put(readString(in), in.readDouble());
                }
                yield sorted;
            }
        };
    }

    private void writeString(DataOutputStream out, String value) throws IOException {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private String readString(DataInputStream in) throws IOException {
        int length = in.readInt();
        if (length < 0 || length > 10 * 1024 * 1024) {
            throw new IOException("Invalid RDB file: bad string length");
        }
        byte[] bytes = in.readNBytes(length);
        if (bytes.length < length) {
            throw new IOException("Invalid RDB file: truncated");
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
