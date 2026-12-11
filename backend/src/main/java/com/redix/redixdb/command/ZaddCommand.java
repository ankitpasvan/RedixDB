package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;

public class ZaddCommand implements Command {

    private final DataStore store;

    public ZaddCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "ZADD";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() < 3 || args.size() % 2 == 0) {
            return CommandRegistry.wrongArgs(name());
        }
        Map<String, Double> members = new LinkedHashMap<>();
        for (int i = 1; i < args.size(); i += 2) {
            double score;
            try {
                score = Double.parseDouble(args.get(i));
            } catch (NumberFormatException e) {
                return CommandResult.error("ERR value is not a valid float");
            }
            if (Double.isNaN(score)) {
                return CommandResult.error("ERR value is not a valid float");
            }
            members.put(args.get(i + 1), score);
        }
        return CommandResult.integer(store.sortedSetAdd(args.get(0), members));
    }
}
