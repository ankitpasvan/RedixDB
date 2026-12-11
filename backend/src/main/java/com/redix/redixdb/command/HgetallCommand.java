package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class HgetallCommand implements Command {

    private final DataStore store;

    public HgetallCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "HGETALL";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() != 1) {
            return CommandRegistry.wrongArgs(name());
        }
        List<String> flat = new ArrayList<>();
        store.hashGetAll(args.get(0)).forEach((field, value) -> {
            flat.add(field);
            flat.add(value);
        });
        return CommandResult.array(flat);
    }
}
