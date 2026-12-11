package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;

public class DelCommand implements Command {

    private final DataStore store;

    public DelCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "DEL";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.isEmpty()) {
            return CommandRegistry.wrongArgs(name());
        }
        long deleted = 0L;
        for (String key : args) {
            if (store.delete(key)) {
                deleted++;
            }
        }
        return CommandResult.integer(deleted);
    }
}
