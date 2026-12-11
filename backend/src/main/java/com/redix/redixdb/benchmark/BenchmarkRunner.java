package com.redix.redixdb.benchmark;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class BenchmarkRunner {

    public record Result(int clients, int requestsPerClient, long totalRequests,
                         long elapsedMillis, double requestsPerSecond,
                         double avgMillis, double p95Millis, double p99Millis) {
    }

    public Result run(String host, int port, int clients, int requestsPerClient) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(clients);
        CountDownLatch ready = new CountDownLatch(clients);
        CountDownLatch start = new CountDownLatch(1);
        List<long[]> latencies = new ArrayList<>();
        for (int i = 0; i < clients; i++) {
            latencies.add(new long[requestsPerClient]);
        }
        List<Exception> failures = new ArrayList<>();

        for (int client = 0; client < clients; client++) {
            int clientIndex = client;
            pool.submit(() -> {
                try (Socket socket = new Socket(host, port)) {
                    socket.setTcpNoDelay(true);
                    OutputStream output = socket.getOutputStream();
                    BufferedReader reader = new BufferedReader(new InputStreamReader(
                            socket.getInputStream(), StandardCharsets.UTF_8));
                    ready.countDown();
                    start.await();
                    for (int i = 0; i < requestsPerClient; i++) {
                        String key = "bench:" + clientIndex + ":" + (i % 100);
                        String command = (i % 2 == 0)
                                ? "SET " + key + " value" + i + "\r\n"
                                : "GET " + key + "\r\n";
                        long began = System.nanoTime();
                        output.write(command.getBytes(StandardCharsets.UTF_8));
                        output.flush();
                        String first = reader.readLine();
                        if (first == null) {
                            throw new IOException("Server closed connection");
                        }
                        if (first.startsWith("$") && !first.equals("$-1")) {
                            reader.readLine();
                        }
                        latencies.get(clientIndex)[i] = System.nanoTime() - began;
                    }
                } catch (Exception e) {
                    synchronized (failures) {
                        failures.add(e);
                    }
                    ready.countDown();
                }
            });
        }

        ready.await(10, TimeUnit.SECONDS);
        long began = System.nanoTime();
        start.countDown();
        pool.shutdown();
        if (!pool.awaitTermination(120, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Benchmark did not finish in time");
        }
        long elapsedMillis = (System.nanoTime() - began) / 1_000_000L;
        if (!failures.isEmpty()) {
            throw failures.get(0);
        }

        long[] all = latencies.stream().flatMapToLong(Arrays::stream).sorted().toArray();
        double avgMillis = Arrays.stream(all).average().orElse(0) / 1_000_000.0;
        double p95 = percentile(all, 95) / 1_000_000.0;
        double p99 = percentile(all, 99) / 1_000_000.0;
        long total = (long) clients * requestsPerClient;
        double rps = elapsedMillis == 0 ? total : total * 1000.0 / elapsedMillis;
        return new Result(clients, requestsPerClient, total, elapsedMillis, rps, avgMillis, p95, p99);
    }

    private long percentile(long[] sorted, int percentile) {
        if (sorted.length == 0) {
            return 0L;
        }
        int index = (int) Math.ceil(percentile / 100.0 * sorted.length) - 1;
        return sorted[Math.max(0, Math.min(index, sorted.length - 1))];
    }

    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : "127.0.0.1";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 6379;
        int clients = args.length > 2 ? Integer.parseInt(args[2]) : 10;
        int requests = args.length > 3 ? Integer.parseInt(args[3]) : 10000;
        Result result = new BenchmarkRunner().run(host, port, clients, requests);
        System.out.printf(
                "clients=%d requestsPerClient=%d total=%d elapsedMs=%d rps=%.0f avgMs=%.3f p95Ms=%.3f p99Ms=%.3f%n",
                result.clients(), result.requestsPerClient(), result.totalRequests(),
                result.elapsedMillis(), result.requestsPerSecond(),
                result.avgMillis(), result.p95Millis(), result.p99Millis());
    }
}
