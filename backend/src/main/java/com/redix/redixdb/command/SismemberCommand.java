package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;

public class SismemberCommand implements Command {

    private final DataStore store;

    public SismemberCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "SISMEMBER";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() != 2) {
            return CommandRegistry.wrongArgs(name());
        }
        return CommandResult.integer(store.setContains(args.get(0), args.get(1)) ? 1L : 0L);
    }
}
