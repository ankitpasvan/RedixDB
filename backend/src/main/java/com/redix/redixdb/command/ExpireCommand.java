package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;

public class ExpireCommand implements Command {

    private final DataStore store;

    public ExpireCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "EXPIRE";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() != 2) {
            return CommandRegistry.wrongArgs(name());
        }
        long seconds;
        try {
            seconds = Long.parseLong(args.get(1));
        } catch (NumberFormatException e) {
            return CommandResult.error("ERR value is not an integer or out of range");
        }
        boolean result = store.expire(args.get(0), seconds * 1000L);
        return CommandResult.integer(result ? 1L : 0L);
    }
}
