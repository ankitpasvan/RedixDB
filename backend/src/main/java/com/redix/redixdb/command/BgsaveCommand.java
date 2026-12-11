package com.redix.redixdb.command;

import com.redix.redixdb.persistence.RdbSnapshot;
import com.redix.redixdb.storage.DataStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

public class BgsaveCommand implements Command {

    private static final Logger log = LoggerFactory.getLogger(BgsaveCommand.class);

    private final DataStore store;
    private final Path rdbPath;
    private final RdbSnapshot snapshot = new RdbSnapshot();

    public BgsaveCommand(DataStore store, Path rdbPath) {
        this.store = Objects.requireNonNull(store, "store must not be null");
        this.rdbPath = Objects.requireNonNull(rdbPath, "rdbPath must not be null");
    }

    @Override
    public String name() {
        return "BGSAVE";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (!args.isEmpty()) {
            return CommandRegistry.wrongArgs(name());
        }
        Thread thread = new Thread(() -> {
            try {
                snapshot.save(store, rdbPath);
            } catch (IOException e) {
                log.error("Background RDB save failed", e);
            }
        }, "redixdb-bgsave");
        thread.setDaemon(true);
        thread.start();
        return CommandResult.simple("Background saving started");
    }
}
