package com.redix.redixdb.command;

import com.redix.redixdb.persistence.AofWriter;
import com.redix.redixdb.storage.DataStore;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

public class BgrewriteaofCommand implements Command {

    private final DataStore store;
    private final AofWriter aofWriter;

    public BgrewriteaofCommand(DataStore store, AofWriter aofWriter) {
        this.store = Objects.requireNonNull(store, "store must not be null");
        this.aofWriter = Objects.requireNonNull(aofWriter, "aofWriter must not be null");
    }

    @Override
    public String name() {
        return "BGREWRITEAOF";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (!args.isEmpty()) {
            return CommandRegistry.wrongArgs(name());
        }
        try {
            aofWriter.rewrite(store);
            return CommandResult.simple("Background append only file rewriting started");
        } catch (IOException e) {
            return CommandResult.error("ERR " + e.getMessage());
        }
    }
}
