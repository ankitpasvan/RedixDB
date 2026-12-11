package com.redix.redixdb.persistence;

import com.redix.redixdb.protocol.RespEncoder;
import com.redix.redixdb.storage.DataStore;
import com.redix.redixdb.storage.SnapshotEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AofWriter implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(AofWriter.class);

    private final Path path;
    private final RespEncoder encoder = new RespEncoder();
    private OutputStream output;

    public AofWriter(Path path) throws IOException {
        this.path = path;
        open();
    }

    private void open() throws IOException {
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        output = new BufferedOutputStream(Files.newOutputStream(path,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND));
    }

    public synchronized void append(List<String> parts) {
        try {
            output.write(encoder.encodeArray(normalize(parts)));
            output.flush();
        } catch (IOException e) {
            log.error("Failed to append to AOF {}", path, e);
        }
    }

    static List<String> normalize(List<String> parts) {
        String name = parts.get(0).toUpperCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        if (name.equals("SET") && parts.size() == 5) {
            String option = parts.get(3).toUpperCase(Locale.ROOT);
            try {
                long amount = Long.parseLong(parts.get(4));
                if (option.equals("EX")) {
                    return List.of("SET", parts.get(1), parts.get(2), "PXAT", Long.toString(now + amount * 1000L));
                }
                if (option.equals("PX")) {
                    return List.of("SET", parts.get(1), parts.get(2), "PXAT", Long.toString(now + amount));
                }
            } catch (NumberFormatException ignored) {
                return parts;
            }
        }
        if (name.equals("EXPIRE") && parts.size() == 3) {
            try {
                long seconds = Long.parseLong(parts.get(2));
                return List.of("PEXPIREAT", parts.get(1), Long.toString(now + seconds * 1000L));
            } catch (NumberFormatException ignored) {
                return parts;
            }
        }
        return parts;
    }

    public synchronized void rewrite(DataStore store) throws IOException {
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        try (OutputStream tempOut = new BufferedOutputStream(Files.newOutputStream(temp,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING))) {
            for (Map.Entry<String, SnapshotEntry> item : store.snapshot().entrySet()) {
                for (List<String> command : toCommands(item.getKey(), item.getValue())) {
                    tempOut.write(encoder.encodeArray(command));
                }
            }
        }
        output.close();
        Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        open();
        log.info("AOF rewritten: {}", path);
    }

    @SuppressWarnings("unchecked")
    private List<List<String>> toCommands(String key, SnapshotEntry entry) {
        List<List<String>> commands = new ArrayList<>();
        switch (entry.type()) {
            case STRING -> {
                if (entry.expireAtMillis() >= 0) {
                    commands.add(List.of("SET", key, (String) entry.value(),
                            "PXAT", Long.toString(entry.expireAtMillis())));
                } else {
                    commands.add(List.of("SET", key, (String) entry.value()));
                }
            }
            case LIST -> {
                List<String> command = new ArrayList<>(List.of("RPUSH", key));
                command.addAll((List<String>) entry.value());
                commands.add(command);
            }
            case SET -> {
                List<String> command = new ArrayList<>(List.of("SADD", key));
                command.addAll((java.util.Set<String>) entry.value());
                commands.add(command);
            }
            case HASH -> {
                List<String> command = new ArrayList<>(List.of("HSET", key));
                ((Map<String, String>) entry.value()).forEach((field, value) -> {
                    command.add(field);
                    command.add(value);
                });
                commands.add(command);
            }
            case SORTED_SET -> {
                List<String> command = new ArrayList<>(List.of("ZADD", key));
                ((Map<String, Double>) entry.value()).forEach((member, score) -> {
                    command.add(Double.toString(score));
                    command.add(member);
                });
                commands.add(command);
            }
        }
        if (entry.type() != com.redix.redixdb.storage.DataType.STRING && entry.expireAtMillis() >= 0) {
            commands.add(List.of("PEXPIREAT", key, Long.toString(entry.expireAtMillis())));
        }
        return commands;
    }

    public Path path() {
        return path;
    }

    @Override
    public synchronized void close() throws IOException {
        if (output != null) {
            output.close();
            output = null;
        }
    }
}
