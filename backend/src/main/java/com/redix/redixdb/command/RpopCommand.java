package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;

public class RpopCommand implements Command {

    private final DataStore store;

    public RpopCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "RPOP";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() == 1) {
            List<String> popped = store.listPop(args.get(0), false, 1);
            return popped.isEmpty() ? CommandResult.nil() : CommandResult.bulk(popped.get(0));
        }
        if (args.size() == 2) {
            int count;
            try {
                count = Integer.parseInt(args.get(1));
            } catch (NumberFormatException e) {
                return CommandResult.error("ERR value is not an integer or out of range");
            }
            if (count < 0) {
                return CommandResult.error("ERR value is out of range, must be positive");
            }
            if (count == 0) {
                return CommandResult.array(List.of());
            }
            List<String> popped = store.listPop(args.get(0), false, count);
            return popped.isEmpty() ? CommandResult.nil() : CommandResult.array(popped);
        }
        return CommandRegistry.wrongArgs(name());
    }
}
