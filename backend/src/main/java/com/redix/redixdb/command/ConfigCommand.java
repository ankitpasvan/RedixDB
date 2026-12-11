package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;
import com.redix.redixdb.storage.EvictionPolicy;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class ConfigCommand implements Command {

    private final DataStore store;

    public ConfigCommand(DataStore store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    @Override
    public String name() {
        return "CONFIG";
    }

    @Override
    public CommandResult execute(List<String> args) {
        if (args.size() < 2) {
            return CommandRegistry.wrongArgs(name());
        }
        String sub = args.get(0).toUpperCase(Locale.ROOT);
        String parameter = args.get(1).toLowerCase(Locale.ROOT);
        if (sub.equals("GET") && args.size() == 2) {
            return switch (parameter) {
                case "maxmemory" -> CommandResult.array(
                        List.of("maxmemory", Long.toString(store.getMaxMemoryBytes())));
                case "maxmemory-policy" -> CommandResult.array(
                        List.of("maxmemory-policy", store.getEvictionPolicy().configName()));
                default -> CommandResult.array(List.of());
            };
        }
        if (sub.equals("SET") && args.size() == 3) {
            try {
                switch (parameter) {
                    case "maxmemory" -> store.setMaxMemoryBytes(Long.parseLong(args.get(2)));
                    case "maxmemory-policy" -> store.setEvictionPolicy(
                            EvictionPolicy.fromConfig(args.get(2)));
                    default -> {
                        return CommandResult.error(
                                "ERR Unsupported CONFIG parameter: " + parameter);
                    }
                }
                return CommandResult.ok();
            } catch (NumberFormatException e) {
                return CommandResult.error("ERR value is not an integer or out of range");
            } catch (IllegalArgumentException e) {
                return CommandResult.error("ERR " + e.getMessage());
            }
        }
        return CommandResult.error("ERR syntax error");
    }
}
