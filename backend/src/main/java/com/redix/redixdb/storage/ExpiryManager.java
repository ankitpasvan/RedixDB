package com.redix.redixdb.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ExpiryManager implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(ExpiryManager.class);

    private final DataStore store;
    private final long intervalMillis;
    private ScheduledExecutorService scheduler;

    public ExpiryManager(DataStore store, long intervalMillis) {
        this.store = Objects.requireNonNull(store, "store must not be null");
        if (intervalMillis <= 0) {
            throw new IllegalArgumentException("interval must be positive");
        }
        this.intervalMillis = intervalMillis;
    }

    public synchronized void start() {
        if (scheduler != null) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "redixdb-expiry");
            thread.setDaemon(true);
            return thread;
        });
        scheduler.scheduleAtFixedRate(() -> {
            try {
                int removed = store.purgeExpired();
                if (removed > 0) {
                    log.debug("Active expiry removed {} key(s)", removed);
                }
            } catch (RuntimeException e) {
                log.warn("Active expiry failed", e);
            }
        }, intervalMillis, intervalMillis, TimeUnit.MILLISECONDS);
        log.info("Active expiry started, interval {} ms", intervalMillis);
    }

    @Override
    public synchronized void close() {
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }
}
