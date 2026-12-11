package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;

public class HsetCommand implements Command {

    private final DataStore store;

    public HsetCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "HSET";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() < 3 || args.size() % 2 == 0) {
            return CommandRegistry.wrongArgs(name());
        }
        Map<String, String> fields = new LinkedHashMap<>();
        for (int i = 1; i < args.size(); i += 2) {
            fields.put(args.get(i), args.get(i + 1));
        }
        return CommandResult.integer(store.hashSet(args.get(0), fields));
    }
}
