package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class GetCommand implements Command {

    private final DataStore store;

    public GetCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "GET";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() != 1) {
            return CommandRegistry.wrongArgs(name());
        }
        Optional<String> value = store.get(args.get(0));
        return value.map(CommandResult::bulk).orElseGet(CommandResult::nil);
    }
}
