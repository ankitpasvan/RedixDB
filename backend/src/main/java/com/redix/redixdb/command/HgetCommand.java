package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;

public class HgetCommand implements Command {

    private final DataStore store;

    public HgetCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "HGET";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() != 2) {
            return CommandRegistry.wrongArgs(name());
        }
        return store.hashGet(args.get(0), args.get(1))
                .map(CommandResult::bulk)
                .orElseGet(CommandResult::nil);
    }
}
