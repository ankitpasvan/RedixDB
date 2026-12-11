package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;

public class ZcardCommand implements Command {

    private final DataStore store;

    public ZcardCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "ZCARD";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() != 1) {
            return CommandRegistry.wrongArgs(name());
        }
        return CommandResult.integer(store.sortedSetCard(args.get(0)));
    }
}
