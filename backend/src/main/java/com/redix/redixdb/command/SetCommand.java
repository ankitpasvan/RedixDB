package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class SetCommand implements Command {

    private final DataStore store;

    public SetCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "SET";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() == 2) {
            store.set(args.get(0), args.get(1));
            return CommandResult.ok();
        }
        if (args.size() == 4) {
            String option = args.get(2).toUpperCase(Locale.ROOT);
            long amount;
            try {
                amount = Long.parseLong(args.get(3));
            } catch (NumberFormatException e) {
                return CommandResult.error("ERR value is not an integer or out of range");
            }
            if (amount <= 0) {
                return CommandResult.error("ERR invalid expire time in 'set' command");
            }
            if (option.equals("EX")) {
                store.set(args.get(0), args.get(1), amount * 1000L);
                return CommandResult.ok();
            }
            if (option.equals("PX")) {
                store.set(args.get(0), args.get(1), amount);
                return CommandResult.ok();
            }
            if (option.equals("EXAT")) {
                store.setAt(args.get(0), args.get(1), amount * 1000L);
                return CommandResult.ok();
            }
            if (option.equals("PXAT")) {
                store.setAt(args.get(0), args.get(1), amount);
                return CommandResult.ok();
            }
            return CommandResult.error("ERR syntax error");
        }
        return CommandRegistry.wrongArgs(name());
    }
}
