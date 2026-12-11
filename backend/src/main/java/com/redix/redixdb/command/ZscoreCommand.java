package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;
import com.redix.redixdb.storage.SortedSetValue;
import java.util.List;
import java.util.Objects;

public class ZscoreCommand implements Command {

    private final DataStore store;

    public ZscoreCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "ZSCORE";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() != 2) {
            return CommandRegistry.wrongArgs(name());
        }
        return store.sortedSetScore(args.get(0), args.get(1))
                .map(score -> CommandResult.bulk(SortedSetValue.formatScore(score)))
                .orElseGet(CommandResult::nil);
    }
}
