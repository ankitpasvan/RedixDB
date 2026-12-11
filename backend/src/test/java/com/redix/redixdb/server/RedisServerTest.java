package com.redix.redixdb.server;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RedisServerTest {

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
        }, "redixdb-test-server");
        serverThread.start();
        long deadline = System.currentTimeMillis() + 5000;
        while (!server.isRunning() && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        assertTrue(server.isRunning());
        assertTrue(server.getPort() > 0);
    }

    @AfterEach
    void tearDown() throws Exception {
        server.stop();
        serverThread.join(5000);
    }

    private String sendAndRead(Socket socket, String request, int lines) throws IOException {
        OutputStream output = socket.getOutputStream();
        output.write(request.getBytes(StandardCharsets.UTF_8));
        output.flush();
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder response = new StringBuilder();
        for (int i = 0; i < lines; i++) {
            String line = reader.readLine();
            if (line == null) {
                break;
            }
            response.append(line).append("\r\n");
        }
        return response.toString();
    }

    @Test
    void clientCanSetAndGetOverTcp() throws Exception {
        try (Socket socket = new Socket("127.0.0.1", server.getPort())) {
            assertEquals("+OK\r\n", sendAndRead(socket,
                    "*3\r\n$3\r\nSET\r\n$4\r\nname\r\n$5\r\nankit\r\n", 1));
            assertEquals("$5\r\nankit\r\n", sendAndRead(socket,
                    "*2\r\n$3\r\nGET\r\n$4\r\nname\r\n", 2));
        }
    }

    @Test
    void inlinePingWorksOverTcp() throws Exception {
        try (Socket socket = new Socket("127.0.0.1", server.getPort())) {
            assertEquals("+PONG\r\n", sendAndRead(socket, "PING\r\n", 1));
        }
    }

    @Test
    void secondClientSeesDataWrittenByFirstClient() throws Exception {
        try (Socket first = new Socket("127.0.0.1", server.getPort())) {
            assertEquals("+OK\r\n", sendAndRead(first,
                    "*3\r\n$3\r\nSET\r\n$4\r\ncity\r\n$7\r\nlucknow\r\n", 1));
        }
        try (Socket second = new Socket("127.0.0.1", server.getPort())) {
            assertEquals("$7\r\nlucknow\r\n", sendAndRead(second,
                    "*2\r\n$3\r\nGET\r\n$4\r\ncity\r\n", 2));
        }
    }

    @Test
    void unknownCommandReturnsErrorOverTcp() throws Exception {
        try (Socket socket = new Socket("127.0.0.1", server.getPort())) {
            String response = sendAndRead(socket, "*1\r\n$4\r\nNOPE\r\n", 1);
            assertTrue(response.startsWith("-ERR unknown command"));
        }
    }
}
