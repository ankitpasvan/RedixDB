package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;

public class LlenCommand implements Command {

    private final DataStore store;

    public LlenCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "LLEN";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() != 1) {
            return CommandRegistry.wrongArgs(name());
        }
        return CommandResult.integer(store.listLength(args.get(0)));
    }
}
