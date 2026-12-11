package com.redix.redixdb.command;

import com.redix.redixdb.storage.DataStore;
import com.redix.redixdb.storage.WrongTypeException;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.ArrayList;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;

public class CommandRegistry {

    private final Map<String, Command> commands = new ConcurrentHashMap<>();
    private volatile Consumer<List<String>> writeListener;
    private final ReentrantLock executionLock = new ReentrantLock();

    private static final Set<String> WRITE_COMMANDS = Set.of(
            "SET", "DEL", "EXPIRE", "PEXPIREAT", "EXPIREAT", "PERSIST",
            "LPUSH", "RPUSH", "LPOP", "RPOP",
            "SADD", "SREM", "HSET", "HDEL", "ZADD", "ZREM");

    public void setWriteListener(Consumer<List<String>> writeListener) {
        this.writeListener = writeListener;
    }

    public void register(Command command) {
        commands.put(command.name().toUpperCase(Locale.ROOT), command);
    }

    public CommandResult dispatch(List<String> parts) {
        executionLock.lock();
        try {
            return dispatchLocked(parts);
        } finally {
            executionLock.unlock();
        }
    }

    public CommandResult executeTransaction(List<List<String>> queued) {
        executionLock.lock();
        try {
            List<CommandResult> results = new ArrayList<>(queued.size());
            for (List<String> parts : queued) {
                results.add(dispatchLocked(parts));
            }
            return CommandResult.arrayOfResults(results);
        } finally {
            executionLock.unlock();
        }
    }

    public boolean isKnownCommand(String name) {
        return name != null && commands.containsKey(name.toUpperCase(Locale.ROOT));
    }

    private CommandResult dispatchLocked(List<String> parts) {
        if (parts == null || parts.isEmpty() || parts.get(0) == null || parts.get(0).isBlank()) {
            return CommandResult.error("ERR empty command");
        }
        String name = parts.get(0).toUpperCase(Locale.ROOT);
        Command command = commands.get(name);
        if (command == null) {
            return CommandResult.error("ERR unknown command '" + parts.get(0) + "'");
        }
        try {
            CommandResult result = command.execute(parts.subList(1, parts.size()));
            Consumer<List<String>> listener = writeListener;
            if (listener != null && !result.isError() && WRITE_COMMANDS.contains(name)) {
                listener.accept(List.copyOf(parts));
            }
            return result;
        } catch (WrongTypeException e) {
            return CommandResult.error(e.getMessage());
        } catch (IllegalArgumentException e) {
            return CommandResult.error("ERR " + e.getMessage());
        } catch (IllegalStateException e) {
            return CommandResult.error(e.getMessage());
        }
    }

    public static CommandRegistry createDefault(DataStore store) {
        CommandRegistry registry = new CommandRegistry();
        registry.register(new PingCommand());
        registry.register(new SetCommand(store));
        registry.register(new GetCommand(store));
        registry.register(new DelCommand(store));
        registry.register(new ExistsCommand(store));
        registry.register(new ExpireCommand(store));
        registry.register(new TtlCommand(store));
        registry.register(new PttlCommand(store));
        registry.register(new PersistCommand(store));
        registry.register(new ExpireAtCommand(store));
        registry.register(new PexpireAtCommand(store));
        registry.register(new ConfigCommand(store));
        registry.register(new InfoCommand(store));
        registry.register(new LpushCommand(store));
        registry.register(new RpushCommand(store));
        registry.register(new LpopCommand(store));
        registry.register(new RpopCommand(store));
        registry.register(new LrangeCommand(store));
        registry.register(new LlenCommand(store));
        registry.register(new SaddCommand(store));
        registry.register(new SmembersCommand(store));
        registry.register(new SremCommand(store));
        registry.register(new SismemberCommand(store));
        registry.register(new ScardCommand(store));
        registry.register(new HsetCommand(store));
        registry.register(new HgetCommand(store));
        registry.register(new HdelCommand(store));
        registry.register(new HgetallCommand(store));
        registry.register(new HlenCommand(store));
        registry.register(new ZaddCommand(store));
        registry.register(new ZrangeCommand(store));
        registry.register(new ZscoreCommand(store));
        registry.register(new ZremCommand(store));
        registry.register(new ZcardCommand(store));
        return registry;
    }

    public static CommandResult wrongArgs(String commandName) {
        return CommandResult.error(
                "ERR wrong number of arguments for '" + commandName.toLowerCase(Locale.ROOT) + "' command");
    }
}
