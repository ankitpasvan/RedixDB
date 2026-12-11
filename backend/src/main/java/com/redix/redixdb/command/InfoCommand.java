package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;

import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.Objects;

public class InfoCommand implements Command {

    private final DataStore store;

    public InfoCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "INFO";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() > 1) {
            return CommandRegistry.wrongArgs(name());
        }
        long uptimeSeconds = ManagementFactory.getRuntimeMXBean().getUptime() / 1000L;
        String info = "# Server\r\n"
                + "redixdb_version:0.0.1-SNAPSHOT\r\n"
                + "uptime_in_seconds:" + uptimeSeconds + "\r\n"
                + "# Memory\r\n"
                + "used_memory:" + store.usedMemoryBytes() + "\r\n"
                + "maxmemory:" + store.getMaxMemoryBytes() + "\r\n"
                + "maxmemory_policy:" + store.getEvictionPolicy().configName() + "\r\n"
                + "# Stats\r\n"
                + "evicted_keys:" + store.evictedKeys() + "\r\n"
                + "# Keyspace\r\n"
                + "db0:keys=" + store.size() + "\r\n";
        return CommandResult.bulk(info);
    }
}
