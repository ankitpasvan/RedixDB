package com.redix.redixdb.command;

import com.redix.redixdb.persistence.RdbSnapshot;
import com.redix.redixdb.storage.DataStore;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

public class SaveCommand implements Command {

    private final DataStore store;
    private final Path rdbPath;
    private final RdbSnapshot snapshot = new RdbSnapshot();

    public SaveCommand(DataStore store, Path rdbPath) {
        this.store = Objects.requireNonNull(store, "store must not be null");
        this.rdbPath = Objects.requireNonNull(rdbPath, "rdbPath must not be null");
    }

    @Override
    public String name() {
        return "SAVE";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (!args.isEmpty()) {
            return CommandRegistry.wrongArgs(name());
        }
        try {
            snapshot.save(store, rdbPath);
            return CommandResult.ok();
        } catch (IOException e) {
            return CommandResult.error("ERR " + e.getMessage());
        }
    }
}
