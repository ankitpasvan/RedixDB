package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;

public class ExistsCommand implements Command {

    private final DataStore store;

    public ExistsCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "EXISTS";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.isEmpty()) {
            return CommandRegistry.wrongArgs(name());
        }
        long count = 0L;
        for (String key : args) {
            if (store.exists(key)) {
                count++;
            }
        }
        return CommandResult.integer(count);
    }
}
