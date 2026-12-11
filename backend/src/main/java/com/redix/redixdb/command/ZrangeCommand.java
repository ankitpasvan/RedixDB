package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;

public class ZrangeCommand implements Command {

    private final DataStore store;

    public ZrangeCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "ZRANGE";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() != 3 && args.size() != 4) {
            return CommandRegistry.wrongArgs(name());
        }
        boolean withScores = false;
        if (args.size() == 4) {
            if (!args.get(3).equalsIgnoreCase("WITHSCORES")) {
                return CommandResult.error("ERR syntax error");
            }
            withScores = true;
        }
        try {
            int start = Integer.parseInt(args.get(1));
            int stop = Integer.parseInt(args.get(2));
            return CommandResult.array(store.sortedSetRange(args.get(0), start, stop, withScores));
        } catch (NumberFormatException e) {
            return CommandResult.error("ERR value is not an integer or out of range");
        }
    }
}
