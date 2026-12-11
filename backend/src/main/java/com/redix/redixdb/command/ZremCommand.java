package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;

public class ZremCommand implements Command {

    private final DataStore store;

    public ZremCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "ZREM";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() < 2) {
            return CommandRegistry.wrongArgs(name());
        }
        return CommandResult.integer(store.sortedSetRemove(args.get(0), args.subList(1, args.size())));
    }
}
