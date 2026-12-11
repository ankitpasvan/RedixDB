package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;

public class LpushCommand implements Command {

    private final DataStore store;

    public LpushCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "LPUSH";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() < 2) {
            return CommandRegistry.wrongArgs(name());
        }
        return CommandResult.integer(store.listPush(args.get(0), true, args.subList(1, args.size())));
    }
}
