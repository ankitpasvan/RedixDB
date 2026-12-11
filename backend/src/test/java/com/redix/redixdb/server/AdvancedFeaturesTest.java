package com.redix.redixdb.server;

import com.redix.redixdb.benchmark.BenchmarkRunner;
import com.redix.redixdb.storage.InMemoryDataStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdvancedFeaturesTest {

    private RedisServer server;
    private Thread serverThread;

    @BeforeEach
    void setUp() throws Exception {
        server = new RedisServer(0, new InMemoryDataStore());
        serverThread = new Thread(() -> {
            try {
                server.start();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }, "redixdb-advanced-test-server");
        serverThread.start();
        long deadline = System.currentTimeMillis() + 5000;
        while (!server.isRunning() && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        assertTrue(server.isRunning());
    }

    @AfterEach
    void tearDown() throws Exception {
        server.stop();
        serverThread.join(5000);
    }

    private static class Client implements AutoCloseable {
        final Socket socket;
        final OutputStream output;
        final BufferedReader reader;

        Client(int port) throws IOException {
            socket = new Socket("127.0.0.1", port);
            socket.setSoTimeout(5000);
            output = socket.getOutputStream();
            reader = new BufferedReader(new InputStreamReader(
                    socket.getInputStream(), StandardCharsets.UTF_8));
        }

        void send(String command) throws IOException {
            output.write((command + "\r\n").getBytes(StandardCharsets.UTF_8));
            output.flush();
        }

        List<String> readLines(int count) throws IOException {
            List<String> lines = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                lines.add(reader.readLine());
            }
            return lines;
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }

    @Test
    void pubSubDeliversMessageToSubscriber() throws Exception {
        try (Client subscriber = new Client(server.getPort());
             Client publisher = new Client(server.getPort())) {
            subscriber.send("SUBSCRIBE news");
            assertEquals(List.of("*3", "$9", "subscribe", "$4", "news", ":1"),
                    subscriber.readLines(6));

            publisher.send("PUBLISH news hello");
            assertEquals(":1", publisher.readLines(1).get(0));
            assertEquals(List.of("*3", "$7", "message", "$4", "news", "$5", "hello"),
                    subscriber.readLines(7));

            subscriber.send("UNSUBSCRIBE news");
            assertEquals(List.of("*3", "$11", "unsubscribe", "$4", "news", ":0"),
                    subscriber.readLines(6));

            publisher.send("PUBLISH news again");
            assertEquals(":0", publisher.readLines(1).get(0));
        }
    }

    @Test
    void subscribeModeRejectsNormalCommands() throws Exception {
        try (Client client = new Client(server.getPort())) {
            client.send("SUBSCRIBE news");
            client.readLines(6);
            client.send("GET name");
            String error = client.readLines(1).get(0);
            assertTrue(error.startsWith("-ERR"));
            client.send("PING");
            assertEquals("+PONG", client.readLines(1).get(0));
        }
    }

    @Test
    void multiExecRunsQueuedCommandsTogether() throws Exception {
        try (Client client = new Client(server.getPort())) {
            client.send("MULTI");
            assertEquals("+OK", client.readLines(1).get(0));
            client.send("SET name ankit");
            assertEquals("+QUEUED", client.readLines(1).get(0));
            client.send("INCRBY count 5");
            String unknown = client.readLines(1).get(0);
            assertTrue(unknown.startsWith("-ERR unknown command"));
            client.send("RPUSH tasks a b");
            assertEquals("+QUEUED", client.readLines(1).get(0));
            client.send("EXEC");
            assertEquals(List.of("*2", "+OK", ":2"), client.readLines(3));
            client.send("GET name");
            assertEquals(List.of("$5", "ankit"), client.readLines(2));
        }
    }

    @Test
    void discardDropsQueuedCommands() throws Exception {
        try (Client client = new Client(server.getPort())) {
            client.send("EXEC");
            assertTrue(client.readLines(1).get(0).startsWith("-ERR EXEC without MULTI"));
            client.send("MULTI");
            client.readLines(1);
            client.send("SET ghost value");
            client.readLines(1);
            client.send("DISCARD");
            assertEquals("+OK", client.readLines(1).get(0));
            client.send("GET ghost");
            assertEquals("$-1", client.readLines(1).get(0));
        }
    }

    @Test
    void pipeliningHandlesManyCommandsInOneWrite() throws Exception {
        try (Client client = new Client(server.getPort())) {
            StringBuilder batch = new StringBuilder();
            for (int i = 0; i < 100; i++) {
                batch.append("SET pipe").append(i).append(" v").append(i).append("\r\n");
            }
            client.output.write(batch.toString().getBytes(StandardCharsets.UTF_8));
            client.output.flush();
            for (int i = 0; i < 100; i++) {
                assertEquals("+OK", client.reader.readLine());
            }
            client.send("GET pipe99");
            assertEquals(List.of("$3", "v99"), client.readLines(2));
        }
    }

    @Test
    void benchmarkRunsAgainstServer() throws Exception {
        BenchmarkRunner.Result result = new BenchmarkRunner().run(
                "127.0.0.1", server.getPort(), 2, 100);
        assertEquals(200L, result.totalRequests());
        assertTrue(result.requestsPerSecond() > 0);
        assertTrue(result.avgMillis() >= 0);
    }
}
