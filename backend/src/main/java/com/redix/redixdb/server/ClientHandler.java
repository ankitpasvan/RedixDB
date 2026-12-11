package com.redix.redixdb.server;

import com.redix.redixdb.command.CommandRegistry;
import com.redix.redixdb.command.CommandResult;
import com.redix.redixdb.protocol.RespEncoder;
import com.redix.redixdb.protocol.RespException;
import com.redix.redixdb.protocol.RespParser;
import com.redix.redixdb.pubsub.ClientSession;
import com.redix.redixdb.pubsub.PubSubManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ClientHandler implements Runnable, ClientSession {

    private static final Logger log = LoggerFactory.getLogger(ClientHandler.class);
    private static final Set<String> SUBSCRIBE_MODE_COMMANDS =
            Set.of("SUBSCRIBE", "UNSUBSCRIBE", "PING", "QUIT");

    private final Socket socket;
    private final CommandRegistry registry;
    private final PubSubManager pubSubManager;
    private final RespParser parser = new RespParser();
    private final RespEncoder encoder = new RespEncoder();
    private final Set<String> subscriptions = ConcurrentHashMap.newKeySet();
    private final Object writeLock = new Object();
    private OutputStream output;
    private boolean inMulti;
    private final List<List<String>> queuedCommands = new ArrayList<>();

    public ClientHandler(Socket socket, CommandRegistry registry, PubSubManager pubSubManager) {
        this.socket = Objects.requireNonNull(socket, "socket must not be null");
        this.registry = Objects.requireNonNull(registry, "registry must not be null");
        this.pubSubManager = Objects.requireNonNull(pubSubManager, "pubSubManager must not be null");
    }

    @Override
    public String id() {
        return String.valueOf(socket.getRemoteSocketAddress());
    }

    @Override
    public void send(byte[] data) {
        synchronized (writeLock) {
            if (output == null) {
                return;
            }
            try {
                output.write(data);
                output.flush();
            } catch (IOException e) {
                log.warn("Failed to send to client {}: {}", id(), e.getMessage());
            }
        }
    }

    @Override
    public void run() {
        String client = id();
        log.info("Client connected: {}", client);
        try (socket;
             InputStream input = new BufferedInputStream(socket.getInputStream())) {
            output = socket.getOutputStream();
            List<String> parts;
            while ((parts = parser.parseCommand(input)) != null) {
                if (parts.isEmpty()) {
                    continue;
                }
                if (!handle(parts)) {
                    break;
                }
            }
        } catch (RespException e) {
            log.warn("Protocol error from {}: {}", client, e.getMessage());
            send(encoder.encode(CommandResult.error("ERR " + e.getMessage())));
        } catch (IOException e) {
            log.warn("Client connection closed with error {}: {}", client, e.getMessage());
        } finally {
            pubSubManager.unsubscribeAll(this);
            log.info("Client disconnected: {}", client);
        }
    }

    private boolean handle(List<String> parts) {
        String name = parts.get(0).toUpperCase(Locale.ROOT);

        if (!subscriptions.isEmpty() && !SUBSCRIBE_MODE_COMMANDS.contains(name)) {
            send(encoder.encode(CommandResult.error(
                    "ERR Can't execute '" + name.toLowerCase(Locale.ROOT)
                            + "': only SUBSCRIBE / UNSUBSCRIBE / PING / QUIT are allowed in this context")));
            return true;
        }

        switch (name) {
            case "QUIT" -> {
                send(encoder.encode(CommandResult.ok()));
                return false;
            }
            case "SUBSCRIBE" -> {
                if (parts.size() < 2) {
                    send(encoder.encode(CommandRegistry.wrongArgs("SUBSCRIBE")));
                    return true;
                }
                for (String channel : parts.subList(1, parts.size())) {
                    subscriptions.add(channel);
                    int count = pubSubManager.subscribe(this, channel);
                    send(encoder.encodeResults(List.of(
                            CommandResult.bulk("subscribe"),
                            CommandResult.bulk(channel),
                            CommandResult.integer(count))));
                }
                return true;
            }
            case "UNSUBSCRIBE" -> {
                List<String> channels = parts.size() < 2
                        ? new ArrayList<>(subscriptions)
                        : parts.subList(1, parts.size());
                if (channels.isEmpty()) {
                    send(encoder.encodeResults(List.of(
                            CommandResult.bulk("unsubscribe"),
                            CommandResult.nil(),
                            CommandResult.integer(0))));
                    return true;
                }
                for (String channel : channels) {
                    subscriptions.remove(channel);
                    int count = pubSubManager.unsubscribe(this, channel);
                    send(encoder.encodeResults(List.of(
                            CommandResult.bulk("unsubscribe"),
                            CommandResult.bulk(channel),
                            CommandResult.integer(count))));
                }
                return true;
            }
            case "MULTI" -> {
                if (inMulti) {
                    send(encoder.encode(CommandResult.error("ERR MULTI calls can not be nested")));
                } else {
                    inMulti = true;
                    queuedCommands.clear();
                    send(encoder.encode(CommandResult.ok()));
                }
                return true;
            }
            case "EXEC" -> {
                if (!inMulti) {
                    send(encoder.encode(CommandResult.error("ERR EXEC without MULTI")));
                } else {
                    inMulti = false;
                    List<List<String>> toRun = new ArrayList<>(queuedCommands);
                    queuedCommands.clear();
                    send(encoder.encode(registry.executeTransaction(toRun)));
                }
                return true;
            }
            case "DISCARD" -> {
                if (!inMulti) {
                    send(encoder.encode(CommandResult.error("ERR DISCARD without MULTI")));
                } else {
                    inMulti = false;
                    queuedCommands.clear();
                    send(encoder.encode(CommandResult.ok()));
                }
                return true;
            }
            default -> {
                if (inMulti) {
                    if (!registry.isKnownCommand(name)) {
                        send(encoder.encode(CommandResult.error(
                                "ERR unknown command '" + parts.get(0) + "'")));
                    } else {
                        queuedCommands.add(List.copyOf(parts));
                        send(encoder.encode(CommandResult.simple("QUEUED")));
                    }
                } else {
                    send(encoder.encode(registry.dispatch(parts)));
                }
                return true;
            }
        }
    }
}
