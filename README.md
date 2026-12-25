![RedixDB](assets/banner.jpg)

# RedixDB

**Live demo:** https://redixdb-demo.onrender.com - try commands in the browser (public demo data is temporary and shared; the free service may take a moment to wake up).

A Redis-inspired in-memory database built from scratch in **Java 21** — no Spring Boot in the engine, no Redis server, no Redis client library. RedixDB speaks the RESP protocol over TCP, so Redis clients and plain telnet can talk to it.

Built as a systems project to understand how an in-memory database actually works inside: protocol parsing, command dispatch, typed storage, expiry, persistence, eviction, Pub/Sub and transactions.

## Features

- **RESP protocol** parser and encoder (array commands and inline commands), with protocol-error handling and message-size limits
- **TCP server** with a bounded thread pool (8–64 threads, queue of 128)
- **44 commands** across strings, lists, sets, hashes and sorted sets
- **Expiry**: `SET ... EX/PX/EXAT/PXAT`, `EXPIRE`, `TTL`, `PTTL`, `PERSIST`, with lazy expiry on access plus an active background sweeper
- **Persistence**: AOF append log with replay, absolute-expiry rewriting and `BGREWRITEAOF` compaction; RDB binary snapshots with `SAVE`/`BGSAVE`, written atomically via temp file + move
- **Eviction**: `maxmemory` with `allkeys-lru`, `allkeys-lfu` and `noeviction` (OOM) policies, `CONFIG GET/SET`, `INFO`
- **Pub/Sub**: `SUBSCRIBE`, `UNSUBSCRIBE`, `PUBLISH`, with Redis-style subscribe-mode command restrictions
- **Transactions**: `MULTI`, `EXEC`, `DISCARD` — queued commands execute atomically under a lock
- **Pipelining**: many commands in one write, answered in order
- **Benchmark tool** in Java measuring throughput and avg/p95/p99 latency
- **65 automated tests**: storage, commands, protocol, server sockets, expiry, data structures, persistence, eviction, Pub/Sub, transactions, pipelining, benchmarking

## Architecture

```
Client (redis-cli / telnet / app)
        |  TCP + RESP
        v
RedisServer  ->  ClientHandler (thread pool, Pub/Sub + MULTI state)
        |
        v
RespParser  ->  CommandRegistry (Command pattern, atomic EXEC lock)
        |              |
        |              +-> AOF writer (write commands, absolute expiry)
        v
InMemoryDataStore (ConcurrentHashMap<String, ValueEntry>)
        |
        +-> ExpiryManager (active expiry sweeper)
        +-> Eviction (LRU / LFU / noeviction)
        +-> RDB snapshot (SAVE / BGSAVE)
```

Every value is stored with its type and optional expiry timestamp, which is how `WRONGTYPE` errors and TTL work. Sorted sets keep a `HashMap` for O(1) score lookup plus a `TreeSet` for ranking order.

## Run it

Requirements: Java 21.

```bash
cd backend
./mvnw clean package
java -jar target/redixdb-0.0.1-SNAPSHOT.jar
```

The server listens on port **6379** and stores `appendonly.aof` / `dump.rdb` in `./data`.

Optional arguments: `java -jar app.jar [port] [dataDir] [maxMemoryMB] [policy]`

```bash
java -jar target/redixdb-0.0.1-SNAPSHOT.jar 6379 ./data 256 allkeys-lru
```

### Docker

```bash
docker compose up --build
```

Data survives restarts in the `redixdb-data` volume.

### Talk to it

```bash
redis-cli -p 6379
```

```
SET name ankit
GET name
SET otp 123456 EX 60
TTL otp
RPUSH tasks a b c
LRANGE tasks 0 -1
HSET user:1 name ankit city lucknow
ZADD leaderboard 10 ankit 20 priya
ZRANGE leaderboard 0 -1 WITHSCORES
SUBSCRIBE news
PUBLISH news hello
MULTI
SET a 1
SET b 2
EXEC
INFO
```

No redis-cli? Telnet works too, inline commands are supported:

```bash
telnet 127.0.0.1 6379
PING
```

## Commands

| Area | Commands |
| --- | --- |
| Strings | `SET` (EX/PX/EXAT/PXAT), `GET`, `DEL`, `EXISTS`, `PING` |
| Expiry | `EXPIRE`, `EXPIREAT`, `PEXPIREAT`, `TTL`, `PTTL`, `PERSIST` |
| Lists | `LPUSH`, `RPUSH`, `LPOP`, `RPOP`, `LRANGE`, `LLEN` |
| Sets | `SADD`, `SMEMBERS`, `SREM`, `SISMEMBER`, `SCARD` |
| Hashes | `HSET`, `HGET`, `HDEL`, `HGETALL`, `HLEN` |
| Sorted sets | `ZADD`, `ZRANGE` (WITHSCORES), `ZSCORE`, `ZREM`, `ZCARD` |
| Pub/Sub | `SUBSCRIBE`, `UNSUBSCRIBE`, `PUBLISH` |
| Transactions | `MULTI`, `EXEC`, `DISCARD` |
| Server | `CONFIG GET/SET`, `INFO`, `SAVE`, `BGSAVE`, `BGREWRITEAOF`, `QUIT` |

## Benchmark

The benchmark tool runs N clients, each sending SET/GET requests and recording per-request latency:

```bash
java -cp target/redixdb-0.0.1-SNAPSHOT.jar \
  com.redix.redixdb.benchmark.BenchmarkRunner 127.0.0.1 6379 10 10000
```

Measured on the development laptop (localhost, Java 21, AOF enabled, 10 clients, 100,000 requests, 50/50 SET/GET mix):

```
clients=10 requestsPerClient=10000 total=100000 elapsedMs=1865 rps=53619 avgMs=0.141 p95Ms=0.244 p99Ms=0.474
```

That is **~53.6k requests/second** with p99 latency under half a millisecond. Numbers will differ on other machines — the method matters more than the headline: client count, request count, workload mix and whether persistence was on are all stated.

## Design decisions

- **Command pattern**: every command is its own class behind a registry, so adding a command never means editing a giant if-else chain.
- **RESP before TCP**: the parser was built and unit-tested before the server existed.
- **Absolute expiry in AOF**: `SET otp 123456 EX 60` is logged with the exact expiry timestamp, so a restart does not give the OTP a fresh 60 seconds.
- **Corrupt-tail tolerance**: if a crash leaves a half-written AOF line, replay stops there and keeps everything before it.
- **Atomic RDB writes**: snapshot goes to a temp file first, then moves over the real file, so a crash never leaves a half-written snapshot as the main file.
- **Bounded thread pool**: a connection flood queues and then gets rejected instead of exhausting memory with unbounded threads.
- **Atomic EXEC**: transactions run under a lock so no other client's command interleaves.

## Honest limitations

This is a learning-grade database, not a Redis replacement:

- Real Redis uses a single-threaded event loop with I/O multiplexing; RedixDB uses a thread pool, and command execution is serialized by a lock for transaction atomicity.
- Active expiry and eviction victim selection scan all keys; Redis samples a subset for speed.
- Memory usage is estimated from key/value sizes, not measured from the JVM heap.
- No `WATCH` optimistic locking, no replication, no clustering, no ACLs, no TLS.
- Pub/Sub messages are fire-and-forget: a disconnected subscriber misses them, exactly like Redis.
- AOF fsync policy is flush-per-append; there is no configurable `appendfsync` yet.

## Tests

```bash
cd backend
./mvnw test
```

65 tests cover the storage engine (including concurrent writes), command dispatch, RESP parsing/encoding, real socket clients, expiry timing, all data structures, AOF/RDB restart recovery, eviction policies, Pub/Sub delivery, transaction queueing, pipelining and the benchmark runner.

CI runs the same build on every push and pull request (`.github/workflows/ci.yml`).

## Project structure

```
RedixDB/
  backend/
    src/main/java/com/redix/redixdb/
      storage/      typed in-memory store, expiry, eviction
      command/      one class per command + registry
      protocol/     RESP parser and encoder
      server/       TCP server and client handler
      pubsub/       channel manager
      persistence/  AOF writer/loader, RDB snapshot
      benchmark/    throughput and latency tool
    Dockerfile
  docker-compose.yml
  docs/
```

## License

MIT
