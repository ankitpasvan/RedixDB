package com.redix.redixdb.http;

import com.redix.redixdb.command.CommandRegistry;
import com.redix.redixdb.command.CommandResult;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Executors;

/**
 * Small HTTP demo gateway for platforms that only expose HTTP publicly
 * (for example Render free web services). The real database engine still
 * runs over TCP/RESP; this gateway only forwards a safe allowlist of
 * commands to the same command registry.
 */
public class HttpGateway implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(HttpGateway.class);
    private static final int MAX_BODY_BYTES = 4096;
    private static final int MAX_ARGS = 32;
    private static final int MAX_ARG_LENGTH = 512;

    static final Set<String> ALLOWED_COMMANDS = Set.of(
            "PING", "INFO",
            "SET", "GET", "DEL", "EXISTS",
            "EXPIRE", "TTL", "PTTL", "PERSIST",
            "LPUSH", "RPUSH", "LPOP", "RPOP", "LRANGE", "LLEN",
            "SADD", "SMEMBERS", "SREM", "SISMEMBER", "SCARD",
            "HSET", "HGET", "HDEL", "HGETALL", "HLEN",
            "ZADD", "ZRANGE", "ZSCORE", "ZREM", "ZCARD");

    private final CommandRegistry registry;
    private final int requestedPort;
    private HttpServer server;

    public HttpGateway(CommandRegistry registry, int requestedPort) {
        this.registry = Objects.requireNonNull(registry, "registry must not be null");
        this.requestedPort = requestedPort;
    }

    public synchronized void start() throws IOException {
        if (server != null) {
            return;
        }
        server = HttpServer.create(new InetSocketAddress("0.0.0.0", requestedPort), 0);
        server.createContext("/", this::handleRoot);
        server.createContext("/health", this::handleHealth);
        server.createContext("/api/command", this::handleCommand);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        log.info("RedixDB HTTP demo gateway started on port {}", port());
    }

    public int port() {
        return server == null ? requestedPort : server.getAddress().getPort();
    }

    @Override
    public synchronized void close() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    private void handleRoot(HttpExchange exchange) throws IOException {
        if (!"/".equals(exchange.getRequestURI().getPath())) {
            send(exchange, 404, "text/plain; charset=utf-8", "Not found");
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            send(exchange, 405, "text/plain; charset=utf-8", "Method not allowed");
            return;
        }
        send(exchange, 200, "text/html; charset=utf-8", INDEX_HTML);
    }

    private void handleHealth(HttpExchange exchange) throws IOException {
        send(exchange, 200, "application/json; charset=utf-8",
                "{\"status\":\"ok\",\"service\":\"RedixDB\"}");
    }

    private void handleCommand(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            send(exchange, 200, "text/plain; charset=utf-8", "");
            return;
        }
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            send(exchange, 405, "text/plain; charset=utf-8", "Use POST");
            return;
        }
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            send(exchange, 413, "text/plain; charset=utf-8", "ERR command too large");
            return;
        }
        String commandLine = new String(body, StandardCharsets.UTF_8).trim();
        List<String> parts;
        try {
            parts = parseCommandLine(commandLine);
        } catch (IllegalArgumentException e) {
            send(exchange, 400, "text/plain; charset=utf-8", "ERR " + e.getMessage());
            return;
        }
        if (parts.isEmpty()) {
            send(exchange, 400, "text/plain; charset=utf-8", "ERR empty command");
            return;
        }
        String name = parts.get(0).toUpperCase(Locale.ROOT);
        if (!ALLOWED_COMMANDS.contains(name)) {
            send(exchange, 403, "text/plain; charset=utf-8",
                    "ERR command not allowed in the public demo: " + name);
            return;
        }
        CommandResult result = registry.dispatch(parts);
        send(exchange, 200, "text/plain; charset=utf-8", format(result));
    }

    static List<String> parseCommandLine(String line) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        boolean escaped = false;
        boolean hasCurrent = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (escaped) {
                current.append(c);
                escaped = false;
                hasCurrent = true;
            } else if (c == '\\' && inQuotes) {
                escaped = true;
            } else if (c == '"') {
                inQuotes = !inQuotes;
                hasCurrent = true;
            } else if (Character.isWhitespace(c) && !inQuotes) {
                if (hasCurrent) {
                    parts.add(current.toString());
                    current.setLength(0);
                    hasCurrent = false;
                }
            } else {
                current.append(c);
                hasCurrent = true;
            }
        }
        if (inQuotes) {
            throw new IllegalArgumentException("unterminated quoted string");
        }
        if (hasCurrent) {
            parts.add(current.toString());
        }
        if (parts.size() > MAX_ARGS) {
            throw new IllegalArgumentException("too many arguments");
        }
        for (String part : parts) {
            if (part.length() > MAX_ARG_LENGTH) {
                throw new IllegalArgumentException("argument too long");
            }
        }
        return parts;
    }

    static String format(CommandResult result) {
        return switch (result.kind()) {
            case SIMPLE_STRING, BULK_STRING -> result.value();
            case ERROR -> result.value();
            case INTEGER -> "(integer) " + result.intValue();
            case NIL -> "(nil)";
            case ARRAY -> formatArray(result.arrayValue());
            case ARRAY_OF_RESULTS -> formatResults(result.resultsValue());
        };
    }

    private static String formatArray(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "(empty array)";
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                out.append('\n');
            }
            out.append(i + 1).append(") \"").append(values.get(i)).append('"');
        }
        return out.toString();
    }

    private static String formatResults(List<CommandResult> results) {
        if (results == null || results.isEmpty()) {
            return "(empty array)";
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < results.size(); i++) {
            if (i > 0) {
                out.append('\n');
            }
            out.append(i + 1).append(") ").append(format(results.get(i)));
        }
        return out.toString();
    }

    private static void send(HttpExchange exchange, int status, String contentType, String body)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static final String INDEX_HTML = """
            <!doctype html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <title>RedixDB Live Demo</title>
              <style>
                * { box-sizing: border-box; }
                body { margin: 0; font-family: Inter, system-ui, sans-serif; background: #07111f; color: #eef4ff; }
                main { max-width: 880px; margin: 0 auto; padding: 56px 20px; }
                .badge { display: inline-block; padding: 6px 12px; border: 1px solid #1f6f5b; border-radius: 999px; color: #5eead4; }
                h1 { font-size: clamp(44px, 8vw, 76px); margin: 18px 0 8px; letter-spacing: -2px; }
                p { color: #a8b7cc; font-size: 18px; line-height: 1.6; }
                .card { margin-top: 32px; padding: 22px; background: #0d1b2e; border: 1px solid #1e344f; border-radius: 20px; }
                label { display: block; margin-bottom: 10px; font-weight: 700; }
                .row { display: flex; gap: 10px; }
                input { flex: 1; min-width: 0; padding: 14px 16px; border-radius: 12px; border: 1px solid #2b4767; background: #07111f; color: #fff; font: 16px ui-monospace, monospace; }
                button { padding: 14px 20px; border: 0; border-radius: 12px; background: #00b578; color: #04150e; font-weight: 800; cursor: pointer; }
                .examples { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 14px; }
                .examples button { padding: 8px 11px; background: #13263f; color: #c9dcf5; font: 13px ui-monospace, monospace; }
                pre { min-height: 120px; margin: 18px 0 0; padding: 18px; overflow: auto; white-space: pre-wrap; background: #040b14; border: 1px solid #1e344f; border-radius: 14px; color: #7df0c2; font: 15px/1.6 ui-monospace, monospace; }
                footer { margin-top: 28px; color: #7f91aa; font-size: 14px; }
                a { color: #5eead4; }
                @media (max-width: 640px) { .row { flex-direction: column; } }
              </style>
            </head>
            <body>
              <main>
                <span class="badge">Live demo</span>
                <h1>RedixDB</h1>
                <p>A Redis-inspired in-memory database built from scratch in Java 21. Try real commands against the live engine below.</p>
                <section class="card">
                  <label for="command">Command</label>
                  <div class="row">
                    <input id="command" value="PING" autocomplete="off" spellcheck="false">
                    <button id="run" type="button">Run</button>
                  </div>
                  <div class="examples">
                    <button type="button">SET name Ankit</button>
                    <button type="button">GET name</button>
                    <button type="button">LPUSH tasks learn-java build-redixdb</button>
                    <button type="button">LRANGE tasks 0 -1</button>
                    <button type="button">HSET user name Ankit role developer</button>
                    <button type="button">HGETALL user</button>
                    <button type="button">INFO</button>
                  </div>
                  <pre id="output">Ready. Run a command.</pre>
                </section>
                <footer>Public demo data is temporary and shared. Source: <a href="https://github.com/ankitpasvan/RedixDB">github.com/ankitpasvan/RedixDB</a></footer>
              </main>
              <script>
                const input = document.getElementById('command');
                const output = document.getElementById('output');
                async function run() {
                  output.textContent = 'Running...';
                  try {
                    const response = await fetch('/api/command', { method: 'POST', body: input.value });
                    output.textContent = await response.text();
                  } catch (error) {
                    output.textContent = 'Request failed. The free service may be waking up; try again.';
                  }
                }
                document.getElementById('run').addEventListener('click', run);
                input.addEventListener('keydown', event => { if (event.key === 'Enter') run(); });
                document.querySelectorAll('.examples button').forEach(button => {
                  button.addEventListener('click', () => { input.value = button.textContent; run(); });
                });
              </script>
            </body>
            </html>
            """;
}
