package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;

public class HlenCommand implements Command {

    private final DataStore store;

    public HlenCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "HLEN";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() != 1) {
            return CommandRegistry.wrongArgs(name());
        }
        return CommandResult.integer(store.hashLength(args.get(0)));
    }
}
