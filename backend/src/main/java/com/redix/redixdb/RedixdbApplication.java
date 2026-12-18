package com.redix.redixdb;

import com.redix.redixdb.command.BgrewriteaofCommand;
import com.redix.redixdb.command.BgsaveCommand;
import com.redix.redixdb.command.CommandRegistry;
import com.redix.redixdb.command.SaveCommand;
import com.redix.redixdb.http.HttpGateway;
import com.redix.redixdb.persistence.AofLoader;
import com.redix.redixdb.persistence.AofWriter;
import com.redix.redixdb.persistence.RdbSnapshot;
import com.redix.redixdb.server.RedisServer;
import com.redix.redixdb.storage.EvictionPolicy;
import com.redix.redixdb.storage.ExpiryManager;
import com.redix.redixdb.storage.InMemoryDataStore;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class RedixdbApplication {

    public static final int DEFAULT_PORT = 6379;

    public static void main(String[] args) throws IOException {
        int port = resolvePort(args);
        Path dataDir = args != null && args.length > 1 ? Path.of(args[1]) : Path.of("data");
        Files.createDirectories(dataDir);
        Path aofPath = dataDir.resolve("appendonly.aof");
        Path rdbPath = dataDir.resolve("dump.rdb");

        InMemoryDataStore store = new InMemoryDataStore();
        if (args != null && args.length > 2) {
            store.setMaxMemoryBytes(Long.parseLong(args[2]) * 1024L * 1024L);
        }
        if (args != null && args.length > 3) {
            store.setEvictionPolicy(EvictionPolicy.fromConfig(args[3]));
        }
        CommandRegistry registry = CommandRegistry.createDefault(store);

        if (Files.exists(aofPath) && Files.size(aofPath) > 0) {
            new AofLoader().load(aofPath, registry);
        } else {
            new RdbSnapshot().load(store, rdbPath);
        }

        AofWriter aofWriter = new AofWriter(aofPath);
        registry.setWriteListener(aofWriter::append);
        registry.register(new SaveCommand(store, rdbPath));
        registry.register(new BgsaveCommand(store, rdbPath));
        registry.register(new BgrewriteaofCommand(store, aofWriter));

        ExpiryManager expiryManager = new ExpiryManager(store, 100L);
        expiryManager.start();
        RedisServer server = new RedisServer(port, registry);
        HttpGateway httpGateway = startHttpGatewayIfConfigured(registry, store, args);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            expiryManager.close();
            if (httpGateway != null) {
                httpGateway.close();
            }
            server.stop();
            try {
                aofWriter.close();
            } catch (IOException ignored) {
                // Nothing useful can be done while the JVM is shutting down.
            }
        }, "redixdb-shutdown"));
        System.out.println("RedixDB started on port " + port + ", data dir " + dataDir.toAbsolutePath() + ".");
        server.start();
    }

    private static HttpGateway startHttpGatewayIfConfigured(
            CommandRegistry registry, InMemoryDataStore store, String[] args) throws IOException {
        String httpPort = System.getenv("REDIX_HTTP_PORT");
        if (httpPort == null || httpPort.isBlank()) {
            httpPort = System.getenv("PORT");
        }
        if (httpPort == null || httpPort.isBlank()) {
            return null;
        }
        int parsedPort = Integer.parseInt(httpPort.trim());
        if (parsedPort <= 0 || parsedPort > 65535) {
            throw new IllegalArgumentException("HTTP port must be between 1 and 65535");
        }
        if (args == null || args.length <= 2) {
            // Public demo safety: keep the shared demo inside a small memory budget.
            store.setMaxMemoryBytes(64L * 1024L * 1024L);
            store.setEvictionPolicy(EvictionPolicy.ALLKEYS_LRU);
        }
        HttpGateway gateway = new HttpGateway(registry, parsedPort);
        gateway.start();
        System.out.println("RedixDB HTTP demo gateway started on port " + gateway.port() + ".");
        return gateway;
    }

    static int resolvePort(String[] args) {
        if (args == null || args.length == 0) {
            return DEFAULT_PORT;
        }
        try {
            int port = Integer.parseInt(args[0]);
            if (port < 0 || port > 65535) {
                throw new IllegalArgumentException("port must be between 0 and 65535");
            }
            return port;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("port must be a number: " + args[0], e);
        }
    }
}
