package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;

public class LrangeCommand implements Command {

    private final DataStore store;

    public LrangeCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "LRANGE";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() != 3) {
            return CommandRegistry.wrongArgs(name());
        }
        try {
            int start = Integer.parseInt(args.get(1));
            int stop = Integer.parseInt(args.get(2));
            return CommandResult.array(store.listRange(args.get(0), start, stop));
        } catch (NumberFormatException e) {
            return CommandResult.error("ERR value is not an integer or out of range");
        }
    }
}
