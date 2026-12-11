package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;

public class ExpireAtCommand implements Command {

    private final DataStore store;

    public ExpireAtCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "EXPIREAT";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() != 2) {
            return CommandRegistry.wrongArgs(name());
        }
        try {
            long epochSeconds = Long.parseLong(args.get(1));
            return CommandResult.integer(store.expireAt(args.get(0), epochSeconds * 1000L) ? 1L : 0L);
        } catch (NumberFormatException e) {
            return CommandResult.error("ERR value is not an integer or out of range");
        }
    }
}
