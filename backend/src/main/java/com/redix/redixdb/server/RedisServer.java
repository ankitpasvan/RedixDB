package com.redix.redixdb.server;

import com.redix.redixdb.command.CommandRegistry;
import com.redix.redixdb.command.PublishCommand;
import com.redix.redixdb.pubsub.PubSubManager;
import com.redix.redixdb.storage.DataStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class RedisServer {

    private static final Logger log = LoggerFactory.getLogger(RedisServer.class);

    private final int requestedPort;
    private final CommandRegistry registry;
    private final ExecutorService clientPool;
    private final PubSubManager pubSubManager = new PubSubManager();
    private volatile boolean running;
    private ServerSocket serverSocket;

    public RedisServer(int port, DataStore store) {
        this(port, CommandRegistry.createDefault(
                Objects.requireNonNull(store, "store must not be null")));
    }

    public RedisServer(int port, CommandRegistry registry) {
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("port must be between 0 and 65535");
        }
        this.requestedPort = port;
        this.registry = Objects.requireNonNull(registry, "registry must not be null");
        this.registry.register(new PublishCommand(pubSubManager));
        this.clientPool = new ThreadPoolExecutor(
                8, 64, 60L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(128));
    }

    public void start() throws IOException {
        serverSocket = new ServerSocket(requestedPort);
        running = true;
        log.info("RedixDB listening on port {}", getPort());
        while (running) {
            try {
                Socket client = serverSocket.accept();
                try {
                    clientPool.execute(new ClientHandler(client, registry, pubSubManager));
                } catch (RejectedExecutionException e) {
                    log.warn("Server busy, rejecting client {}", client.getRemoteSocketAddress());
                    client.close();
                }
            } catch (IOException e) {
                if (running) {
                    log.error("Failed to accept client connection", e);
                }
            }
        }
    }

    public void stop() {
        running = false;
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException e) {
                log.warn("Error while closing server socket", e);
            }
        }
        clientPool.shutdownNow();
        log.info("RedixDB stopped");
    }

    public PubSubManager pubSubManager() {
        return pubSubManager;
    }

    public boolean isRunning() {
        return running;
    }

    public int getPort() {
        return serverSocket != null ? serverSocket.getLocalPort() : requestedPort;
    }
}
